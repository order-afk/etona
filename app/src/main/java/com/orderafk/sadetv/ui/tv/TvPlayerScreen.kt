package com.orderafk.sadetv.ui.tv

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.orderafk.sadetv.R
import com.orderafk.sadetv.data.settings.ThemeMode
import com.orderafk.sadetv.player.PlaybackAction
import com.orderafk.sadetv.player.PlaybackState
import com.orderafk.sadetv.ui.AutoHideEffect
import com.orderafk.sadetv.ui.CardShape
import com.orderafk.sadetv.ui.ChannelLogo
import com.orderafk.sadetv.ui.ChannelUi
import com.orderafk.sadetv.ui.CornerClockBadge
import com.orderafk.sadetv.ui.FullscreenEffect
import com.orderafk.sadetv.ui.HomeUiState
import com.orderafk.sadetv.ui.MutedBadge
import com.orderafk.sadetv.ui.PlayerActions
import com.orderafk.sadetv.ui.PlayerUiState
import com.orderafk.sadetv.ui.ScheduleUi
import com.orderafk.sadetv.ui.isTurkish
import kotlinx.coroutines.delay

/** What lies over the picture. At most one at a time. */
internal enum class TvOverlay { NONE, DRAWER, MENU, SETTINGS }

/** What the TV player can ask for beyond the Touch player. */
internal interface TvPlayerActions : PlayerActions {
    fun onSelectCategory(categoryId: String)

    /** One press, one step; the menu has no page for the picture shape. */
    fun onCycleAspectMode()

    /** For remotes with separate keys. Each does nothing if it is already so. */
    fun onPause()
    fun onResume()

    /** The drawer is about to open: show the tab of the channel on air. */
    fun onOpenDrawer()

    /** The channel whose next programs are on screen beside the drawer; null when none are. */
    fun onShowSchedule(channelId: String?)
    fun onThemeMode(mode: ThemeMode)
}

internal const val INFO_BAR_TAG = "info_bar"
internal const val EXIT_DIALOG_TAG = "tv_exit_dialog"
internal const val NUMBER_OSD_TAG = "tv_number_osd"
private const val NUMBER_OSD_MS = 2_000L

private data class NumberOsd(val text: String, val token: Int)

/**
 * Fullscreen TV with the G10 key map (SPEC §4.2). Without an overlay the root
 * itself holds the focus and handles the keys; every overlay takes the focus
 * and returns it when it closes.
 *
 * @param schedule the answer to [TvPlayerActions.onShowSchedule].
 * @param video the video surface, drawn below everything else.
 * @param settings drawn over everything; call the parameter to close it. The number
 *   changes whenever the settings must take the focus back.
 * @param clock the time in epoch milliseconds, for the progress of the program.
 */
@Composable
internal fun TvPlayerScreen(
    state: PlayerUiState,
    home: HomeUiState,
    schedule: ScheduleUi?,
    themeMode: ThemeMode,
    actions: TvPlayerActions,
    video: @Composable () -> Unit,
    settings: @Composable (refocus: Int, onClose: () -> Unit) -> Unit,
    clock: () -> Long = System::currentTimeMillis,
) {
    var overlay by rememberSaveable { mutableStateOf(TvOverlay.NONE) }
    var scheduleOpen by remember { mutableStateOf(false) }
    var infoVisible by rememberSaveable { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    var numberOsd by remember { mutableStateOf<NumberOsd?>(null) }
    var osdToken by remember { mutableIntStateOf(0) }
    val rootFocus = remember { FocusRequester() }
    var rootFocused by remember { mutableStateOf(false) }
    var refocus by remember { mutableIntStateOf(0) }

    val playback = state.playback
    // Nothing to watch: keep the channel name and the buttons in view.
    val pinned = playback is PlaybackState.Failed || playback is PlaybackState.Paused
    val emptySlotFormat = stringResource(R.string.tv_favorite_slot_empty)

    fun showInfo() {
        interactions++
        infoVisible = true
    }

    fun openDrawer() {
        actions.onOpenDrawer()
        scheduleOpen = false
        overlay = TvOverlay.DRAWER
    }

    FullscreenEffect(keepScreenOn = !pinned)
    AutoHideEffect(infoVisible && !pinned && overlay == TvOverlay.NONE && !confirmExit, interactions) { infoVisible = false }
    LaunchedEffect(state.channel?.id) { showInfo() }
    LaunchedEffect(overlay, confirmExit) {
        if (overlay == TvOverlay.NONE && !confirmExit) rootFocus.tryRequestFocus()
        if (overlay != TvOverlay.NONE) confirmExit = false
    }
    // Buttons lose the focus when a finger is used, and can only take it again once the remote is back.
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(inputMode, rootFocused) {
        if (inputMode == InputMode.Keyboard && rootFocused && overlay != TvOverlay.NONE) refocus++
    }
    LaunchedEffect(numberOsd?.token) {
        val shown = numberOsd ?: return@LaunchedEffect
        delay(NUMBER_OSD_MS)
        if (numberOsd?.token == shown.token) numberOsd = null
    }
    BackHandler {
        when {
            confirmExit -> confirmExit = false
            overlay != TvOverlay.NONE -> overlay = TvOverlay.NONE
            else -> confirmExit = true
        }
    }

    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            // Before any overlay sees them. Android must not see them either, neither press nor
            // release: it would change the volume of the device or look for another player.
            .onPreviewKeyEvent { event ->
                val action: () -> Unit = when (event.key) {
                    Key.MediaPlayPause -> actions::onTogglePause
                    Key.MediaPlay -> actions::onResume
                    Key.MediaPause -> actions::onPause
                    Key.VolumeMute -> actions::onToggleMute
                    else -> return@onPreviewKeyEvent false
                }
                if (event.pressedKey != null && !event.isRepeat) {
                    showInfo()
                    action()
                }
                true
            }
            .onKeyEvent { event ->
                val key = event.pressedKey ?: return@onKeyEvent false
                if (key == Key.Back) {
                    // Unclaimed, Compose would use it to move the focus out of the panel
                    // instead, and no BackHandler, here or in the panel, would hear of it.
                    if (!event.isRepeat) backDispatcher?.onBackPressed()
                    return@onKeyEvent true
                }
                if (confirmExit) return@onKeyEvent rootFocused && key in NAVIGATION_KEYS
                if (overlay != TvOverlay.NONE) {
                    // The overlay lost its focus, e.g. because the focused row is gone: give it back.
                    if (rootFocused && key in NAVIGATION_KEYS) refocus++
                    return@onKeyEvent rootFocused && key in NAVIGATION_KEYS
                }
                val slot = key.numberKeySlot()
                if (slot != null) {
                    if (!event.isRepeat) {
                        val target = home.allChannels.filter { it.isFavorite }.getOrNull(slot - 1)
                        osdToken++
                        if (target != null) {
                            showInfo()
                            actions.onZap(target.id)
                            numberOsd = NumberOsd("$slot · ${target.name}", osdToken)
                        } else {
                            numberOsd = NumberOsd(emptySlotFormat.format(slot), osdToken)
                        }
                    }
                    return@onKeyEvent true
                }
                val action: () -> Unit = when (key) {
                    Key.DirectionUp, Key.ChannelUp -> ({ showInfo(); actions.onNext() })
                    Key.DirectionDown, Key.ChannelDown -> ({ showInfo(); actions.onPrevious() })
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.DirectionLeft -> ::openDrawer
                    Key.DirectionRight -> ({ overlay = TvOverlay.MENU })
                    else -> return@onKeyEvent false
                }
                // One press is one channel, however long the button is held.
                if (!event.isRepeat) action()
                true
            }
            .onFocusChanged { rootFocused = it.isFocused }
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        video()
        // Without a remote: the left half opens the channels, the right half the menu.
        Box(Modifier.fillMaxSize().onTap { x -> if (x < 0.5f) openDrawer() else overlay = TvOverlay.MENU })

        // An open panel would cover half of it.
        if (overlay == TvOverlay.NONE && (infoVisible || pinned)) state.channel?.let { InfoBar(it, clock) }
        if (overlay == TvOverlay.NONE && (state.showClockOverlay || state.isMuted)) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.showClockOverlay) {
                    CornerClockBadge(style = MaterialTheme.typography.bodySmall, clock = clock)
                }
                if (state.isMuted) {
                    MutedBadge(style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        numberOsd?.takeIf { overlay == TvOverlay.NONE && !confirmExit }?.let { NumberOsdBadge(it.text) }
        // Beside the schedule only a strip of it would be visible.
        if (!confirmExit && (overlay != TvOverlay.DRAWER || !scheduleOpen)) {
            StatusCard(
                playback = playback,
                enabled = overlay == TvOverlay.NONE && !confirmExit,
                rootFocused = rootFocused,
                // Centered in the part of the screen that no panel covers.
                modifier = Modifier.padding(
                    start = if (overlay == TvOverlay.DRAWER) DrawerWidth else 0.dp,
                    end = if (overlay == TvOverlay.MENU) QuickMenuWidth else 0.dp,
                ),
                onAction = actions::onPlaybackAction,
                onLeft = ::openDrawer,
                onRight = { overlay = TvOverlay.MENU },
                onLeaving = { rootFocus.tryRequestFocus() },
            )
        }

        val close = { overlay = TvOverlay.NONE }
        when (overlay) {
            TvOverlay.NONE -> Unit
            TvOverlay.DRAWER -> ChannelDrawer(
                state = home,
                currentId = state.channel?.id,
                refocus = refocus,
                schedule = schedule,
                scheduleOpen = scheduleOpen,
                clock = clock,
                onScheduleOpen = { scheduleOpen = it },
                onShowSchedule = actions::onShowSchedule,
                onSelectCategory = actions::onSelectCategory,
                onSelectChannel = { id ->
                    close()
                    showInfo()
                    actions.onZap(id)
                },
                onClose = close,
            )
            TvOverlay.MENU -> QuickMenu(
                state = state,
                themeMode = themeMode,
                refocus = refocus,
                actions = actions,
                onOpenSettings = { overlay = TvOverlay.SETTINGS },
                onClose = close,
            )
            TvOverlay.SETTINGS -> settings(refocus, close)
        }

        if (confirmExit) {
            ExitConfirmDialog(
                onStay = { confirmExit = false },
                onExit = {
                    confirmExit = false
                    actions.onExit()
                },
            )
        }
    }
}

private val NAVIGATION_KEYS = setOf(
    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight,
    Key.DirectionCenter, Key.Enter, Key.NumPadEnter,
)

/** Channel, current program with its times, and next program at the bottom of the screen. */
@Composable
private fun BoxScope.InfoBar(channel: ChannelUi, clock: () -> Long) = TvPanelContent {
    Row(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .testTag(INFO_BAR_TAG)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = PANEL_ALPHA))
            .padding(horizontal = 40.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(
            name = channel.name,
            logo = channel.logo,
            monogramStyle = MaterialTheme.typography.titleLarge,
            modifier = Modifier.size(width = 112.dp, height = 72.dp),
        )
        Column(Modifier.weight(1f)) {
            TvLine(channel.name, MaterialTheme.typography.titleMedium) // 20sp bold
            channel.now?.let {
                TvLine(stringResource(R.string.now_playing, it), MaterialTheme.typography.bodyMedium)
            }
            if (channel.nowStart != null && channel.nowStop != null) {
                ProgramTimeLine(channel.nowStart, channel.nowStop, clock)
            }
            channel.next?.let {
                TvLine(stringResource(R.string.next_playing, it), MaterialTheme.typography.bodySmall)
            }
        }
        Text(stringResource(R.string.tv_key_hint), style = MaterialTheme.typography.bodySmall)
    }
}

/** A line of its own, so that a long title cannot cut the times off. */
@Composable
private fun ProgramTimeLine(start: Long, stop: Long, clock: () -> Long) {
    val now by rememberMinuteClock(clock)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(programTime(start, turkish = isTurkish()), style = MaterialTheme.typography.bodyMedium)
        ProgramProgress(start, stop, now, Modifier.weight(1f, fill = false).widthIn(max = 320.dp).fillMaxWidth())
        Text(programTime(stop, turkish = isTurkish()), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Tells what the player is doing. When the user must act, the first button has
 * the focus. Up and down still change the channel, and moving past the outer
 * buttons opens the channel list or the menu, as everywhere else.
 */
@Composable
private fun StatusCard(
    playback: PlaybackState,
    enabled: Boolean,
    rootFocused: Boolean,
    onAction: (PlaybackAction) -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onLeaving: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Idle lasts only until the channel list is read.
    val message = if (playback == PlaybackState.Idle) R.string.loading else playback.message ?: return
    val buttonFocus = remember { List(PlaybackAction.entries.size) { FocusRequester() } }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var hasFocus by remember { mutableStateOf(false) }
    val actions = playback.actions

    // The last two keys take the focus back after a finger was used.
    LaunchedEffect(actions, enabled, LocalInputModeManager.current.inputMode, rootFocused) {
        when {
            !enabled -> Unit
            actions.isEmpty() -> onLeaving()
            !hasFocus -> buttonFocus[0].tryRequestFocus()
        }
    }

    CenteredPanel(modifier) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 560.dp)
                .clip(CardShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(2.dp, MaterialTheme.colorScheme.borderVariant, CardShape)
                .padding(horizontal = 32.dp, vertical = 24.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            if (actions.isNotEmpty()) {
                Row(
                    modifier = Modifier.onFocusChanged { hasFocus = it.hasFocus }.onKeyEvent { event ->
                        val target = when (event.pressedKey) {
                            Key.DirectionLeft -> focusedIndex - 1
                            Key.DirectionRight -> focusedIndex + 1
                            else -> return@onKeyEvent false
                        }
                        when {
                            target in actions.indices -> buttonFocus[target].tryRequestFocus()
                            event.isRepeat -> Unit
                            target < 0 -> onLeft()
                            else -> onRight()
                        }
                        true
                    },
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    actions.forEachIndexed { index, action ->
                        TvButton(
                            text = stringResource(action.label),
                            onClick = { onAction(action) },
                            modifier = Modifier
                                .focusRequester(buttonFocus[index])
                                .onFocusChanged { if (it.isFocused) focusedIndex = index },
                            primary = index == 0,
                            enabled = enabled,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredPanel(modifier: Modifier, content: @Composable () -> Unit) = TvPanelContent {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

private fun Key.numberKeySlot(): Int? = when (this) {
    Key.One, Key.NumPad1 -> 1
    Key.Two, Key.NumPad2 -> 2
    Key.Three, Key.NumPad3 -> 3
    Key.Four, Key.NumPad4 -> 4
    Key.Five, Key.NumPad5 -> 5
    Key.Six, Key.NumPad6 -> 6
    Key.Seven, Key.NumPad7 -> 7
    Key.Eight, Key.NumPad8 -> 8
    Key.Nine, Key.NumPad9 -> 9
    else -> null
}

@Composable
private fun BoxScope.NumberOsdBadge(text: String) = TvPanelContent {
    Text(
        text = text,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(32.dp)
            .testTag(NUMBER_OSD_TAG)
            .clip(CardShape)
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.headlineSmall,
        color = Color.White,
    )
}

/**
 * Large, D-pad-friendly exit confirmation overlay. Focus starts on "Kal"
 * and stays trapped between the two buttons until the user chooses or presses Back.
 */
@Composable
private fun BoxScope.ExitConfirmDialog(onStay: () -> Unit, onExit: () -> Unit) = TvPanelContent {
    val stayFocus = remember { FocusRequester() }
    val exitFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { stayFocus.tryRequestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .blockTaps()
            .testTag(EXIT_DIALOG_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 560.dp)
                .clip(CardShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(2.dp, MaterialTheme.colorScheme.borderVariant, CardShape)
                .padding(horizontal = 36.dp, vertical = 28.dp)
                .semantics { liveRegion = LiveRegionMode.Assertive },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = stringResource(R.string.exit_confirm_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.onKeyEvent { event ->
                    when (event.pressedKey) {
                        Key.DirectionLeft -> {
                            exitFocus.tryRequestFocus()
                            true
                        }
                        Key.DirectionRight -> {
                            stayFocus.tryRequestFocus()
                            true
                        }
                        Key.DirectionUp, Key.DirectionDown -> true
                        else -> false
                    }
                },
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                TvButton(
                    text = stringResource(R.string.tv_exit_confirm_exit),
                    onClick = onExit,
                    modifier = Modifier.focusRequester(exitFocus).widthIn(min = 160.dp),
                )
                TvButton(
                    text = stringResource(R.string.tv_exit_confirm_stay),
                    onClick = onStay,
                    modifier = Modifier.focusRequester(stayFocus).widthIn(min = 160.dp),
                    primary = true,
                )
            }
        }
    }
}
