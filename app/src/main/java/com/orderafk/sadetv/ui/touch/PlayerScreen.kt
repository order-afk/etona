package com.orderafk.sadetv.ui.touch

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orderafk.sadetv.R
import com.orderafk.sadetv.data.settings.AspectMode
import com.orderafk.sadetv.player.PlaybackAction
import com.orderafk.sadetv.player.PlaybackState
import com.orderafk.sadetv.ui.AutoHideEffect
import com.orderafk.sadetv.ui.CardShape
import com.orderafk.sadetv.ui.ChannelLogo
import com.orderafk.sadetv.ui.ChannelUi
import com.orderafk.sadetv.ui.CornerClockBadge
import com.orderafk.sadetv.ui.FullscreenEffect
import com.orderafk.sadetv.ui.LandscapeEffect
import com.orderafk.sadetv.ui.MutedBadge
import com.orderafk.sadetv.ui.PlayerActions
import com.orderafk.sadetv.ui.PlayerUiState
import com.orderafk.sadetv.ui.theme.LocalLargeUi
import com.orderafk.sadetv.ui.theme.SadeTvDimens
import kotlinx.coroutines.delay

private val OverlayColor = Color(0xD9000000)

/** Where the five buttons fit side by side, and the channel texts between those of the top bar. */
private val WideLayoutMinWidth = 500.dp

/** Where they also have room for "Kanal Listesi". */
private val FullLabelsMinWidth = 640.dp

/** How long the answer to a tap on the star stays on screen. */
private const val NOTICE_MS = 2_000L

internal const val PLAYER_BACK_TAG = "player_back"
internal const val PLAYER_EXIT_TAG = "player_exit"

private enum class Panel { CHANNELS, PICTURE }

/** @param video the video surface, drawn below everything else. */
@Composable
internal fun PlayerScreen(
    state: PlayerUiState,
    actions: PlayerActions,
    onCloseApp: () -> Unit = {},
    clock: () -> Long = System::currentTimeMillis,
    video: @Composable () -> Unit,
) {
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    // Turned sideways with "Tam ekran". Lasts until the user turns it back or leaves the player.
    var enlarged by rememberSaveable { mutableStateOf(false) }
    var interactions by remember { mutableIntStateOf(0) }
    // Both belong to the channel: the next one starts without a tap and without a notice.
    var starTapped by remember(state.channel?.id) { mutableStateOf(false) }
    var notice by remember(state.channel?.id) { mutableStateOf<Int?>(null) }
    var topBarHeight by remember { mutableIntStateOf(0) }
    var bottomBarHeight by remember { mutableIntStateOf(0) }

    val playback = state.playback
    // Nothing to watch: keep "Kanallar" and the channel list in reach.
    val pinned = playback is PlaybackState.Failed || playback is PlaybackState.Paused

    FullscreenEffect(keepScreenOn = !pinned && playback != PlaybackState.Idle)
    AutoHideEffect(controlsVisible && !pinned && panel == null && !confirmExit, interactions) { controlsVisible = false }
    LaunchedEffect(state.channel?.id, state.channel?.isFavorite) {
        // Not for the stored state, which arrives without anyone asking for it.
        if (starTapped) {
            notice = if (state.channel?.isFavorite == true) R.string.favorite_added else R.string.favorite_removed
            delay(NOTICE_MS)
            notice = null
        }
    }
    LandscapeEffect(enlarged)
    val onBack = {
        when {
            confirmExit -> confirmExit = false
            panel != null -> panel = null
            enlarged -> enlarged = false
            else -> actions.onExit()
        }
    }
    BackHandler(onBack = onBack)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        video()
        // Sits above the video view, which would otherwise swallow the taps.
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.toggle_controls),
            ) { controlsVisible = !controlsVisible },
        )

        if (controlsVisible || pinned) {
            TopOverlay(
                channel = state.channel,
                onBack = onBack,
                onToggleFavorite = { id ->
                    interactions++
                    starTapped = true
                    actions.onToggleFavorite(id)
                },
                onOpenPicture = { interactions++; panel = Panel.PICTURE },
                onRequestExit = { interactions++; confirmExit = true },
                modifier = Modifier.align(Alignment.TopStart).onSizeChanged { topBarHeight = it.height },
            )
            BottomOverlay(
                isPlaying = playback.isActive,
                isMuted = state.isMuted,
                onTogglePause = { interactions++; actions.onTogglePause() },
                onToggleMute = { interactions++; actions.onToggleMute() },
                onPrevious = { interactions++; actions.onPrevious() },
                onNext = { interactions++; actions.onNext() },
                onOpenChannels = { interactions++; panel = Panel.CHANNELS },
                modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomBarHeight = it.height },
            )
            val window = LocalWindowInfo.current.containerSize
            val onAir = playback is PlaybackState.Playing || playback is PlaybackState.Rebuffering
            // Android ignores the request in split screen, and a sideways window has a large picture already.
            val canTurn = LocalActivity.current?.isInMultiWindowMode == false &&
                (enlarged || window.height > window.width)
            // Waits for the height of the bar, so that it does not jump.
            if (onAir && canTurn && bottomBarHeight > 0) {
                val gap = pictureBottomGap(window.width, window.height, fit = state.aspectMode == AspectMode.FIT)
                FullscreenButton(
                    enlarged = enlarged,
                    onClick = { interactions++; enlarged = !enlarged },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(
                            end = 12.dp,
                            bottom = with(LocalDensity.current) { maxOf(gap, bottomBarHeight).toDp() } + 12.dp,
                        ),
                )
            }
        } else if (state.showClockOverlay || state.isMuted) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.showClockOverlay) {
                    CornerClockBadge(style = MaterialTheme.typography.labelMedium, clock = clock)
                }
                if (state.isMuted) {
                    MutedBadge(style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        StatusMessage(playback, actions::onPlaybackAction)
        notice?.let {
            Notice(stringResource(it), below = with(LocalDensity.current) { topBarHeight.toDp() })
        }

        when (panel) {
            Panel.CHANNELS -> SidePanel(stringResource(R.string.channel_list), onClose = { panel = null }) {
                ChannelList(state.playlist, state.channel?.id) { id ->
                    panel = null
                    actions.onZap(id)
                }
            }
            Panel.PICTURE -> SidePanel(stringResource(R.string.picture_panel), onClose = { panel = null }) {
                PicturePanel(
                    aspectMode = state.aspectMode,
                    quality = state.quality,
                    options = state.policy.options,
                    onAspectMode = actions::onSelectAspectMode,
                    onQuality = actions::onSelectQuality,
                    audioBoostEnabled = state.audioBoostEnabled,
                    onAudioBoostEnabled = actions::onAudioBoostEnabled,
                    showClockOverlay = state.showClockOverlay,
                    onShowClockOverlay = actions::onShowClockOverlay,
                )
            }
            null -> Unit
        }
    }

    if (confirmExit) {
        // Pre-read here: LocalizedContent does not penetrate separate AlertDialog windows.
        val title = stringResource(R.string.exit_confirm_title)
        val confirmLabel = stringResource(R.string.close)
        val cancelLabel = stringResource(R.string.exit_confirm_watch)
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            confirmButton = {
                PrimaryButton(
                    text = confirmLabel,
                    onClick = {
                        confirmExit = false
                        onCloseApp()
                    },
                )
            },
            dismissButton = { SecondaryButton(cancelLabel, { confirmExit = false }) },
            title = { Text(title, style = MaterialTheme.typography.titleLarge) },
            shape = CardShape,
        )
    }
}

// ---------------------------------------------------------------- Controls

@Composable
private fun windowWidth(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }

@Composable
private fun TopOverlay(
    channel: ChannelUi?,
    onBack: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenPicture: () -> Unit,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val width = windowWidth()
    val oneLine = width >= WideLayoutMinWidth
    val compact = width < 420.dp
    val largeUi = LocalLargeUi.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OverlayColor)
            .safeDrawingPadding()
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onBack,
                modifier = Modifier.testTag(PLAYER_BACK_TAG),
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = SadeTvDimens.minTouchTarget(largeUi))
                        .padding(horizontal = if (compact) 10.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_back),
                        contentDescription = null,
                        Modifier.size(if (compact) 22.dp else 28.dp),
                    )
                    Text(
                        stringResource(R.string.channel_list_short),
                        style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                }
            }
            // Keeps the icons at the edge, with or without the texts.
            Box(Modifier.weight(1f).padding(horizontal = if (oneLine) 8.dp else 0.dp)) {
                if (oneLine && channel != null) ChannelTexts(channel)
            }
            if (channel != null) {
                OverlayIconButton(
                    icon = if (channel.isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline,
                    description = stringResource(
                        if (channel.isFavorite) R.string.remove_favorite else R.string.add_favorite,
                    ),
                    onClick = { onToggleFavorite(channel.id) },
                    tint = if (channel.isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                )
            }
            OverlayIconButton(R.drawable.ic_settings, stringResource(R.string.picture_panel), onOpenPicture)
            Surface(
                onClick = onRequestExit,
                modifier = Modifier
                    .testTag(PLAYER_EXIT_TAG)
                    .heightIn(min = SadeTvDimens.minTouchTarget(largeUi))
                    .widthIn(min = 48.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (compact) 8.dp else 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_power),
                        contentDescription = null,
                        modifier = Modifier.size(if (compact) 18.dp else 22.dp),
                    )
                    Text(
                        text = stringResource(R.string.close),
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
        if (!oneLine && channel != null) ChannelTexts(channel)
    }
}

/** The icon buttons of the home screen take the color of the text around them, which is not white here. */
@Composable
private fun OverlayIconButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    CompositionLocalProvider(LocalContentColor provides tint) { LargeIconButton(icon, description, onClick) }
}

@Composable
private fun ChannelTexts(channel: ChannelUi) {
    Column {
        OverlayLine(channel.name, MaterialTheme.typography.titleLarge)
        channel.now?.let {
            OverlayLine(stringResource(R.string.now_playing, it), MaterialTheme.typography.bodyMedium)
        }
        channel.next?.let {
            OverlayLine(stringResource(R.string.next_playing, it), MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun OverlayLine(text: String, style: androidx.compose.ui.text.TextStyle) {
    Text(text, color = Color.White, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun BottomOverlay(
    isPlaying: Boolean,
    isMuted: Boolean,
    onTogglePause: () -> Unit,
    onToggleMute: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenChannels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val width = windowWidth()
    val previous = @Composable { row: RowScope ->
        row.ControlButton(R.drawable.ic_previous, stringResource(R.string.previous_channel), onPrevious)
    }
    val next = @Composable { row: RowScope ->
        row.ControlButton(R.drawable.ic_next, stringResource(R.string.next_channel), onNext)
    }
    val pause = @Composable { row: RowScope ->
        row.ControlButton(
            icon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
            label = stringResource(if (isPlaying) R.string.pause else R.string.play),
            onClick = onTogglePause,
        )
    }
    val mute = @Composable { row: RowScope ->
        row.ControlButton(
            icon = if (isMuted) R.drawable.ic_volume_off else R.drawable.ic_volume_on,
            label = stringResource(if (isMuted) R.string.sound_off_short else R.string.sound_on),
            onClick = onToggleMute,
            description = stringResource(if (isMuted) R.string.unmute else R.string.mute),
            tint = if (isMuted) MaterialTheme.colorScheme.primary else Color.White,
        )
    }
    val channelList = @Composable { row: RowScope ->
        row.ControlButton(
            icon = R.drawable.ic_list,
            label = stringResource(
                if (width >= FullLabelsMinWidth) R.string.channel_list else R.string.channel_list_short,
            ),
            onClick = onOpenChannels,
            description = stringResource(R.string.channel_list),
        )
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OverlayColor)
            .safeDrawingPadding()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val spacing = Arrangement.spacedBy(if (width >= FullLabelsMinWidth) 12.dp else 8.dp)
        if (width >= WideLayoutMinWidth) {
            Row(horizontalArrangement = spacing) {
                previous(this)
                pause(this)
                mute(this)
                channelList(this)
                next(this)
            }
        } else {
            // Five buttons side by side would be too small on a phone held upright.
            Row(horizontalArrangement = spacing) {
                previous(this)
                pause(this)
                next(this)
            }
            Row(horizontalArrangement = spacing) {
                mute(this)
                channelList(this)
            }
        }
    }
}

@Composable
private fun RowScope.ControlButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    description: String = label,
    tint: Color = Color.White,
) {
    val largeUi = LocalLargeUi.current
    Surface(
        onClick = onClick,
        modifier = Modifier.weight(1f).semantics { contentDescription = description },
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = if (largeUi) 84.dp else 72.dp)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                Modifier.size(if (largeUi) 36.dp else 32.dp),
                tint = tint,
            )
            Text(
                text = label,
                style = if (largeUi) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ------------------------------------------------------------------ Status

/** A slim banner while the app helps itself; a card with buttons when the user must act. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoxScope.StatusMessage(playback: PlaybackState, onAction: (PlaybackAction) -> Unit) {
    val message = playback.message ?: return
    Surface(
        modifier = Modifier
            .align(Alignment.Center)
            .padding(24.dp)
            .widthIn(max = 560.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = Color.White,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            if (playback.actions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    playback.actions.forEachIndexed { index, action ->
                        val label = stringResource(action.label)
                        if (index == 0) {
                            PrimaryButton(label, onClick = { onAction(action) })
                        } else {
                            SecondaryButton(label, onClick = { onAction(action) })
                        }
                    }
                }
            }
        }
    }
}

/** Says for a moment what a tap has done. [below] is the height of the bar with the channel name. */
@Composable
private fun BoxScope.Notice(text: String, below: Dp) {
    Surface(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(start = 12.dp, top = below + 12.dp, end = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = Color.White,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

// ------------------------------------------------------------------ Panels

/** Right-hand panel over the running video; a tap outside closes it. */
@Composable
private fun BoxScope.SidePanel(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = stringResource(R.string.close),
            onClick = onClose,
        ),
    )
    Surface(
        // Consumes taps between the rows, which would otherwise close the panel.
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .widthIn(max = 400.dp)
            .fillMaxWidth(0.88f)
            .clickable(remember { MutableInteractionSource() }, indication = null) { },
        color = MaterialTheme.colorScheme.surface,
        contentColor = Color.White,
    ) {
        Column(Modifier.safeDrawingPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                SecondaryButton(stringResource(R.string.close), onClose)
            }
            Box(Modifier.padding(top = 12.dp)) { content() }
        }
    }
}

@Composable
private fun ChannelList(channels: List<ChannelUi>, currentId: String?, onSelect: (String) -> Unit) {
    val current = remember { channels.indexOfFirst { it.id == currentId } }
    // Opens with the current channel in view, one row of context above it.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (current - 1).coerceAtLeast(0))
    LazyColumn(state = listState) {
        items(channels, key = { it.id }, contentType = { "channel" }) { channel ->
            PanelRow(selected = channel.id == currentId, onClick = { onSelect(channel.id) }) {
                ChannelLogo(
                    name = channel.name,
                    logo = channel.logo,
                    monogramStyle = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.size(width = 72.dp, height = 52.dp),
                )
                Column(Modifier.padding(start = 12.dp)) {
                    Text(
                        channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    channel.now?.let {
                        Text(
                            stringResource(R.string.now_playing, it),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PanelRow(selected: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = CardShape,
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = if (selected) BorderStroke(3.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
