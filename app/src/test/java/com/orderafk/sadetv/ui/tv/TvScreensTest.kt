package com.orderafk.sadetv.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.orderafk.sadetv.data.channels.Channel
import com.orderafk.sadetv.data.settings.AppLanguage
import com.orderafk.sadetv.data.settings.AspectMode
import com.orderafk.sadetv.data.settings.ThemeMode
import com.orderafk.sadetv.data.settings.UiMode
import com.orderafk.sadetv.data.settings.VideoQuality
import com.orderafk.sadetv.player.FailureReason
import com.orderafk.sadetv.player.PlaybackAction
import com.orderafk.sadetv.player.PlaybackMode
import com.orderafk.sadetv.player.QualityPolicy
import com.orderafk.sadetv.player.PlaybackState
import com.orderafk.sadetv.ui.CLOCK_BADGE_TAG
import com.orderafk.sadetv.ui.CategoryUi
import com.orderafk.sadetv.ui.ChannelUi
import com.orderafk.sadetv.ui.HomeUiState
import com.orderafk.sadetv.ui.LocalizedContent
import com.orderafk.sadetv.ui.MUTED_BADGE_TAG
import com.orderafk.sadetv.ui.PlayerUiState
import com.orderafk.sadetv.ui.ProgramUi
import com.orderafk.sadetv.ui.ScheduleUi
import com.orderafk.sadetv.ui.SettingsActions
import com.orderafk.sadetv.ui.SettingsUiState
import com.orderafk.sadetv.ui.onEmptyActivity
import com.orderafk.sadetv.ui.theme.SadeTvTvTheme
import com.orderafk.sadetv.ui.useRemote
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Drives the TV UI with the keys of the G10 remote, and with a finger. The
 * screens get their state from a tiny stand-in for the view model.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") // 1920x1080, as TV boxes report it
class TvScreensTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val rules: RuleChain = compose.onEmptyActivity()

    private val events = mutableListOf<String>()
    private val national = List(20) { ui("u$it", "Ulusal $it") }
    private val news = List(4) { ui("h$it", "Haber $it") }

    private var category by mutableStateOf("ulusal")
    private var current by mutableStateOf("u12")
    private var playback by mutableStateOf<PlaybackState>(PlaybackState.Playing(channel("u12")))
    private var quality by mutableStateOf(VideoQuality.AUTO)
    private var muted by mutableStateOf(false)
    private var showClock by mutableStateOf(false)
    private var largeUi by mutableStateOf(false)
    private var aspect by mutableStateOf(AspectMode.FIT)

    /** Replaces the device's own idea of whether a finger or the remote is in use. */
    private var inputMode: FakeInputMode? = null
    private var theme by mutableStateOf(ThemeMode.DARK)
    private var favorites by mutableStateOf(emptySet<String>())
    private var newsEmpty by mutableStateOf(false)
    private var settings by mutableStateOf(SettingsUiState(uiMode = UiMode.TV, remoteConfigUrl = "https://a.example/c.json"))
    private var language by mutableStateOf(AppLanguage.TURKISH)
    private var now = START + 30 * MINUTE

    /** The channel whose schedule the screen asks for, and the answer to it. */
    private var scheduleFor by mutableStateOf<String?>(null)
    private var programs: (String) -> List<ProgramUi> = { id ->
        List(2) { ProgramUi("Akış $id ${it + 1}", START + it * 60 * MINUTE, START + (it + 1) * 60 * MINUTE) }
    }
    private var scheduleOverride by mutableStateOf<ScheduleUi?>(null)
    private var fontScale by mutableStateOf(1f)

    /** Changes the channel on air, e.g. to give it program times. */
    private var onAir: ChannelUi.() -> ChannelUi = { this }

    // ------------------------------------------------------------- Key map

    @Test
    fun upAndDown_changeChannelAndShowTheInfoBarForFourSeconds() {
        showPlayer()
        compose.mainClock.advanceTimeBy(5_000)
        infoBar().assertDoesNotExist()

        compose.mainClock.autoAdvance = false
        press(Key.DirectionUp)
        infoBar().assertIsDisplayed()
        compose.onNodeWithText("Şu an: Program u12").assertIsDisplayed()
        compose.onNodeWithText("Sonra: Sonraki u12").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(3_500)
        infoBar().assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_000)
        infoBar().assertDoesNotExist()

        for (key in listOf(Key.DirectionDown, Key.ChannelUp, Key.ChannelDown)) press(key)
        infoBar().assertIsDisplayed()
        assertEquals(listOf("next", "previous", "next", "previous"), events)
    }

    @Test
    fun heldButton_changesOnlyOneChannel() {
        showPlayer()
        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionUp)
            advanceEventTime(3_000) // Long enough for the key to repeat.
            keyUp(Key.DirectionUp)
        }
        assertEquals(listOf("next"), events)
    }

    @Test
    fun okAndLeft_openTheDrawerOnThePlayingChannel() {
        showPlayer()
        for (key in listOf(Key.DirectionCenter, Key.Enter, Key.DirectionLeft)) {
            press(key)
            focused("Ulusal 12").assertIsDisplayed()
            compose.onNodeWithText("İzleniyor").assertIsDisplayed()
            press(Key.Back)
            compose.onNodeWithText("İzleniyor").assertDoesNotExist()
        }
        // The press that opened the drawer must not also choose a channel.
        assertEquals(List(3) { "drawer" }, events)
        press(Key.DirectionUp)
        assertEquals("the keys work again after closing", "next", events.last())
    }

    @Test
    fun back_asksForConfirmationOnlyWithoutOverlay() {
        showPlayer()
        press(Key.DirectionRight)
        press(Key.Back) // Closes the menu.
        compose.onNodeWithTag(EXIT_DIALOG_TAG).assertDoesNotExist()

        press(Key.Back)
        compose.onNodeWithTag(EXIT_DIALOG_TAG).assertIsDisplayed()
        focused("Kal")
        press(Key.DirectionUp)
        focused("Kal") // Focus cannot escape.
        press(Key.DirectionDown)
        focused("Kal")
        press(Key.DirectionLeft)
        focused("Çık")
        press(Key.DirectionRight)
        focused("Kal")
        press(Key.Back) // Dismisses dialog without exiting.
        compose.onNodeWithTag(EXIT_DIALOG_TAG).assertDoesNotExist()
        assertEquals(emptyList<String>(), events)

        press(Key.Back)
        focused("Kal")
        press(Key.DirectionLeft)
        focused("Çık")
        press(Key.DirectionCenter)
        assertEquals(listOf("exit"), events)
    }

    // ------------------------------------------------------------ Info bar

    @Test
    fun infoBar_showsTimesAndProgressOnceAMinute() {
        compose.mainClock.autoAdvance = false
        now = START + 42 * MINUTE
        onAir = { copy(now = "Çok uzun bir program adı ".repeat(12), nowStart = START, nowStop = START + 105 * MINUTE) }
        playback = PlaybackState.Paused(channel("u12")) // The bar stays.
        showPlayer()
        nextFrame()
        compose.onNodeWithText(programTime(START)).assertIsDisplayed() // Whatever the length of the title.
        compose.onNodeWithText(programTime(START + 105 * MINUTE)).assertIsDisplayed()
        progress().assertRangeInfoEquals(ProgressBarRangeInfo(0.4f, 0f..1f))

        now += 21 * MINUTE
        compose.mainClock.advanceTimeBy(MINUTE)
        nextFrame()
        progress().assertRangeInfoEquals(ProgressBarRangeInfo(0.6f, 0f..1f))
    }

    @Test
    fun infoBar_withoutTimesLooksAsBefore() {
        showPlayer()
        infoBar().assertIsDisplayed()
        progress().assertDoesNotExist()
    }

    // -------------------------------------------------------------- Drawer

    @Test
    fun drawer_selectsWithOk() {
        showPlayer()
        press(Key.DirectionLeft)
        press(Key.DirectionDown)
        focused("Ulusal 13").assertIsDisplayed()
        press(Key.DirectionCenter)
        assertEquals(listOf("drawer", "zap u13"), events)
        infoBar().assertIsDisplayed()
        press(Key.DirectionLeft)
        focused("Ulusal 13").assertIsDisplayed()
    }

    @Test
    fun drawer_focusMovesBetweenRowsAndTabsWithoutGettingLost() {
        showPlayer()
        press(Key.DirectionLeft)
        repeat(30) { press(Key.DirectionDown) }
        focused("Ulusal 19").assertIsDisplayed()

        press(Key.DirectionLeft) // From anywhere to the tabs.
        focusedTab("Ulusal")
        press(Key.DirectionDown) // And back to the same row.
        focused("Ulusal 19").assertIsDisplayed()
        repeat(19) { press(Key.DirectionUp) }
        focused("Ulusal 0").assertIsDisplayed()
        press(Key.DirectionUp)
        focusedTab("Ulusal")
        press(Key.DirectionUp)
        focused("Ara")
        press(Key.DirectionUp)
        press(Key.DirectionLeft)
        press(Key.DirectionRight)
        focused("Ara")
        press(Key.DirectionDown) // To the selected tab, not to the nearest one.
        focusedTab("Ulusal")

        press(Key.DirectionRight) // The next tab switches the list at once.
        focusedTab("Haber")
        compose.onNodeWithText("Haber 0").assertIsDisplayed()
        press(Key.DirectionRight)
        focusedTab("Haber")
        press(Key.DirectionDown)
        focused("Haber 0").assertIsDisplayed()

        press(Key.DirectionUp)
        press(Key.DirectionLeft)
        focusedTab("Ulusal")
        press(Key.DirectionDown) // Returns to the channel on air.
        focused("Ulusal 12").assertIsDisplayed()
    }

    @Test
    fun drawer_emptyTabAndVanishingRowsDoNotTrapTheFocus() {
        showPlayer()
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        focusedTab("Favoriler")
        compose.onNodeWithText(
            "Henüz favori kanalınız yok.\nBir kanalı izlerken sağ oka basıp “Favorilere ekle”yi seçin.",
        ).assertIsDisplayed()
        press(Key.DirectionDown)
        focusedTab("Favoriler")

        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        focused("Haber 0").assertIsDisplayed()
        newsEmpty = true // The list is refreshed while a row has the focus.
        compose.waitForIdle()
        press(Key.DirectionDown)
        focusedTab("Haber")
        newsEmpty = false
        compose.waitForIdle()
        press(Key.DirectionDown)
        focused("Haber 0").assertIsDisplayed()
    }

    // ------------------------------------------------------------ Schedule

    @Test
    fun schedule_opensWithRightAndFollowsTheFocus() {
        showPlayer()
        press(Key.DirectionLeft)
        panel().assertDoesNotExist()
        compose.onNodeWithText("Sağ ok: Yayın akışı").assertIsDisplayed()
        press(Key.DirectionRight)
        focused("Ulusal 12")
        inPanel("Ulusal 12").assertIsDisplayed()
        inPanel("Akış u12 1").assertIsDisplayed()
        inPanel(programTime(START)).assertIsDisplayed()
        progress().assertRangeInfoEquals(ProgressBarRangeInfo(0.5f, 0f..1f))
        press(Key.DirectionRight) // Nothing more to open.
        press(Key.DirectionDown)
        focused("Ulusal 13")
        inPanel("Akış u13 1").assertIsDisplayed()
        inPanel("Akış u12 1").assertDoesNotExist()
    }

    @Test
    fun schedule_leftAndBackCloseOnlyThePanel() {
        showPlayer()
        press(Key.DirectionLeft)
        for (key in listOf(Key.DirectionLeft, Key.Back)) {
            press(Key.DirectionRight)
            panel().assertExists()
            press(key)
            panel().assertDoesNotExist()
            focused("Ulusal 12")
        }
        assertNull(scheduleFor)
        press(Key.Back)
        compose.onNodeWithText("İzleniyor").assertDoesNotExist()
    }

    @Test
    fun schedule_heldKeysCountOnce() {
        showPlayer()
        openPanel()
        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionLeft)
            advanceEventTime(3_000)
            keyUp(Key.DirectionLeft)
        }
        compose.waitForIdle()
        panel().assertDoesNotExist()
        focused("Ulusal 12") // Not on to the tabs.
    }

    @Test
    fun schedule_leavingTheRowsClosesIt() {
        current = "u0"
        showPlayer()
        openPanel()
        press(Key.DirectionUp)
        focusedTab("Ulusal")
        panel().assertDoesNotExist()
    }

    @Test
    fun schedule_okPlaysAndTheDrawerReopensWithoutIt() {
        showPlayer()
        openPanel()
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals("zap u13", events.last())
        panel().assertDoesNotExist()
        press(Key.DirectionLeft)
        focused("Ulusal 13")
        panel().assertDoesNotExist()
    }

    @Test
    fun schedule_withoutProgramsSaysSo_butNotWhileLoading() {
        programs = { emptyList() }
        showPlayer()
        openPanel()
        inPanel("Yayın akışı bilgisi yok").assertIsDisplayed()
        scheduleOverride = ScheduleUi("u3", listOf(ProgramUi("Başka kanal", START, START + 60 * MINUTE)))
        compose.waitForIdle()
        inPanel("Başka kanal").assertDoesNotExist()
        inPanel("Yayın akışı bilgisi yok").assertDoesNotExist()
    }

    @Test
    fun schedule_gapInTheFeedMarksNothingAsCurrent() {
        programs = { listOf(ProgramUi("Sonraki program", START + 45 * MINUTE, START + 90 * MINUTE)) }
        showPlayer()
        openPanel()
        inPanel("Sonraki program").assertIsDisplayed()
        progress().assertDoesNotExist()
    }

    @Test
    fun schedule_emptiedListClosesIt() {
        current = "h0"
        category = "haber"
        showPlayer()
        openPanel()
        newsEmpty = true
        compose.waitForIdle()
        panel().assertDoesNotExist()
        press(Key.DirectionDown)
        focusedTab("Haber")
    }

    @Test
    fun schedule_afterTheListEmptiedBackClosesTheDrawer() {
        current = "h0"
        category = "haber"
        showPlayer()
        openPanel()
        newsEmpty = true
        compose.waitForIdle()
        compose.onNodeWithText("Bu bölümde kanal yok.").assertIsDisplayed()
        press(Key.Back) // Not for a panel that nobody can see any more.
        compose.onNodeWithText("Bu bölümde kanal yok.").assertDoesNotExist()
    }

    @Test
    fun schedule_overlappingProgramsMarkOnlyTheFirst() {
        programs = {
            listOf(
                ProgramUi("Uzayan program", START, START + 40 * MINUTE),
                ProgramUi("Erken başlayan", START + 20 * MINUTE, START + 80 * MINUTE),
            )
        }
        showPlayer()
        openPanel()
        inPanel("Erken başlayan").assertIsDisplayed()
        progress().assertRangeInfoEquals(ProgressBarRangeInfo(0.75f, 0f..1f))
    }

    @Test
    fun schedule_hidesTheStatusCardUntilItCloses() {
        showPlayer()
        openPanel()
        playback = PlaybackState.Failed(channel("u12"), FailureReason.OFFLINE, listOf(PlaybackAction.RETRY))
        compose.waitForIdle()
        compose.onNodeWithText("Tekrar Dene").assertDoesNotExist()
        press(Key.Back)
        compose.onNodeWithText("Tekrar Dene").assertExists()
        press(Key.Back)
        focused("Tekrar Dene")
    }

    @Test
    fun schedule_longTitlesAndLargeFontKeepTimesAndHint() {
        fontScale = 1.3f // Player() is wrapped in LocalDensity with this scale; default 1f.
        programs = { List(6) { i -> ProgramUi("Çok uzun bir program adı ".repeat(8), START + i * 60 * MINUTE, START + (i + 1) * 60 * MINUTE) } }
        showPlayer()
        openPanel()
        inPanel(programTime(START)).assertIsDisplayed()
        inPanel("Sol ok: Kapat").assertIsDisplayed()
    }

    @Test
    fun schedule_aFingerClosesIt() {
        showPlayer()
        openPanel()
        panel().performTouchInput { click(center) }
        compose.waitForIdle()
        panel().assertDoesNotExist()
        compose.onNodeWithText("İzleniyor").assertIsDisplayed()
    }

    // -------------------------------------------------------------- Search

    @Test
    fun search_findsAChannelOfAnyTabWithTheRemote() {
        showPlayer()
        openSearch()
        focused("A")
        compose.onNode(hasSetTextAction()).assertDoesNotExist() // Nothing that could open the system keyboard.
        repeat(3) { press(Key.DirectionDown) }
        focused("S")
        press(Key.DirectionCenter)
        query().assertTextEquals("S")
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        focused("O")
        press(Key.DirectionCenter)
        query().assertTextEquals("SO")
        compose.onNodeWithText("Şu an: Program s1").assertIsDisplayed()
        compose.onNodeWithText("Ulusal 0").assertDoesNotExist()

        repeat(3) { press(Key.DirectionRight) }
        focused("R")
        press(Key.DirectionRight) // Past the edge of the keypad: the first result.
        focused("Sözcü TV")
        press(Key.DirectionLeft) // And back to the same key.
        focused("R")
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        assertEquals(listOf("drawer", "zap s1"), events)
        query().assertDoesNotExist()
        compose.onNodeWithText("Ara").assertDoesNotExist()
        infoBar().assertIsDisplayed()
        press(Key.DirectionUp)
        assertEquals("next", events.last())
    }

    @Test
    fun search_backClearsThenReturnsToTheDrawer() {
        showPlayer()
        openSearch()
        press(Key.DirectionCenter)
        query().assertTextEquals("A")
        repeat(6) { press(Key.DirectionRight) }
        focused("Ulusal 0")
        press(Key.Back)
        query().assertTextEquals("Kanal adını yazın")
        focused("F")
        press(Key.Back)
        query().assertDoesNotExist()
        focused("Ara")
        press(Key.DirectionDown)
        focusedTab("Ulusal")
        press(Key.DirectionDown)
        focused("Ulusal 12").assertIsDisplayed()
        press(Key.Back)
        compose.onNodeWithText("Ara").assertDoesNotExist()
        press(Key.DirectionUp)
        assertEquals(listOf("drawer", "next"), events)
    }

    /** The finger takes the focus away; the remote must find it where it was. */
    @Test
    fun search_remoteAfterFingerContinuesAtTheSamePlace() {
        inputMode = FakeInputMode(InputMode.Keyboard)
        showPlayer()
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        press(Key.DirectionUp)
        focused("Ara")
        loseFocusToFinger()
        focused("Ara")
        press(Key.DirectionDown)
        focusedTab("Ulusal")
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        focused("B")
        loseFocusToFinger()
        focused("B")
    }

    @Test
    fun search_focusNeverLeavesThePanel() {
        showPlayer()
        openSearch()
        press(Key.DirectionLeft)
        focused("A")
        press(Key.DirectionUp)
        focused("Kapat")
        press(Key.DirectionUp)
        focused("Kapat")
        press(Key.DirectionRight)
        focused("Ulusal 0")
        press(Key.DirectionUp)
        focused("Ulusal 0")
        repeat(15) { press(Key.DirectionDown) }
        focused("Ulusal 15").assertIsDisplayed()
        press(Key.DirectionRight)
        focused("Ulusal 15")
        press(Key.DirectionLeft)
        focused("Kapat")
        press(Key.DirectionRight) // Always the first result, however far the list was scrolled.
        focused("Ulusal 0").assertIsDisplayed()
        press(Key.DirectionLeft)

        repeat(12) { press(Key.DirectionDown) }
        focused("Temizle")
        press(Key.DirectionLeft)
        focused("Sil")
        press(Key.DirectionLeft)
        focused("Boşluk")
        press(Key.DirectionLeft)
        focused("Boşluk")

        // One result: neither up nor down may jump to the keypad beside it.
        for (symbol in "SOZ") key("$symbol").performClick()
        useRemote()
        compose.waitForIdle()
        press(Key.DirectionDown)
        pressUntilFocused(Key.DirectionRight, "Sözcü TV")
        for (direction in listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionRight)) {
            press(direction)
            focused("Sözcü TV")
        }
    }

    @Test
    fun search_heldRightStopsAtTheEdgeOfTheKeypad() {
        showPlayer()
        openSearch()
        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionRight)
            advanceEventTime(3_000)
            keyUp(Key.DirectionRight)
        }
        compose.waitForIdle()
        focused("F")
    }

    @Test
    fun search_withoutResultsKeepsTheFocusOnTheKeypad() {
        showPlayer()
        openSearch()
        repeat(2) { press(Key.DirectionDown) }
        repeat(4) { press(Key.DirectionRight) }
        focused("Q")
        press(Key.DirectionCenter)
        compose.onNodeWithText("Aradığınız kanal bulunamadı.").assertIsDisplayed()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        focused("R")
        press(Key.DirectionCenter)
        query().assertTextEquals("QR")
    }

    @Test
    fun search_worksWithAFinger() {
        showPlayer(remote = false)
        tapVideo(0.2f)
        compose.onNodeWithText("Ara").assertHeightIsAtLeast(56.dp).performClick()
        for (text in listOf("H", "Boşluk", "4", "Sil", "3")) key(text).assertHeightIsAtLeast(48.dp).performClick()
        query().assertTextEquals("H 3")
        key("Temizle").performClick()
        for (symbol in "HABER3") key("$symbol").performClick()
        compose.onNodeWithText("Haber 3").performClick()
        assertEquals(listOf("drawer", "zap h3"), events)
        query().assertDoesNotExist()

        tapVideo(0.2f)
        compose.onNodeWithText("Ara").performClick()
        key("H").performClick()
        compose.onNodeWithText("Kapat").assertHeightIsAtLeast(48.dp).performClick()
        query().assertDoesNotExist()
        compose.onNodeWithText("İzleniyor").assertIsDisplayed()
    }

    // ---------------------------------------------------------- Quick menu

    @Test
    fun menu_offersQualityFavoriteThemeAndSettings() {
        showPlayer()
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        focused("Kalite")
        press(Key.DirectionCenter)
        focused("Otomatik (önerilen)")
        for (hidden in listOf("2160p", "4K", "360p")) {
            compose.onNodeWithText(hidden, substring = true).assertDoesNotExist()
        }
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        focused("Kalite")
        compose.onNodeWithText("Net (720p)").assertIsDisplayed()

        press(Key.DirectionDown)
        focused("Görüntü")
        for (mode in listOf("Doldur", "Esnet", "Sığdır")) { // One press each, without another page.
            press(Key.DirectionCenter)
            focused("Görüntü").assert(hasText(mode))
        }

        press(Key.DirectionDown)
        focused("Favorilere ekle")
        press(Key.DirectionCenter)
        focused("Favorilerden çıkar")

        press(Key.DirectionDown)
        focused("Ses Yükseltme (+6 dB)")

        press(Key.DirectionDown)
        focused("Tema")
        press(Key.DirectionCenter)
        focused("Koyu")
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        focused("Tema")
        compose.onNodeWithText("Açık").assertIsDisplayed()

        // Back goes one step at a time.
        press(Key.DirectionCenter)
        press(Key.Back)
        focused("Tema")

        press(Key.DirectionDown)
        focused("Ayarlar")
        press(Key.DirectionDown)
        focused("Ayarlar")
        press(Key.DirectionCenter)
        compose.onNodeWithText("Arayüz Modu").assertIsDisplayed()
        assertEquals(listOf("quality P720", "aspect", "aspect", "aspect", "favorite u12", "theme LIGHT"), events)
        press(Key.Back)
        press(Key.DirectionUp)
        assertEquals("next", events.last())
    }

    // ------------------------------------------------------ Pause and mute

    @Test
    fun menu_pausesWithTheRemote_andOkResumes() {
        showPlayer()
        press(Key.DirectionRight)
        focused("Duraklat")
        press(Key.DirectionCenter)
        compose.onNodeWithText("Ayarlar").assertDoesNotExist() // Out of the way of the picture.
        focused("Devam Et")
        press(Key.DirectionCenter)
        assertEquals(listOf("togglePause", "RESUME"), events)
    }

    @Test
    fun menu_mutesWithTheRemote_andTheBadgeStaysWithoutTheInfoBar() {
        showPlayer()
        badge().assertDoesNotExist()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        focused("Ses açık")
        press(Key.DirectionCenter)
        focused("Ses kapalı")
        press(Key.Back)
        compose.mainClock.advanceTimeBy(5_000)
        infoBar().assertDoesNotExist()
        badge().assertIsDisplayed()
        press(Key.DirectionUp) // Another channel is just as silent.
        badge().assertIsDisplayed()
        assertEquals(listOf("mute", "next"), events)
    }

    @Test
    fun mediaKeys_workWithAndWithoutAnOverlay() {
        showPlayer()
        for (open in listOf(null, Key.DirectionRight, Key.DirectionLeft)) {
            events.clear()
            open?.let(::press)
            for (code in listOf(
                KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
            )) {
                playback = PlaybackState.Playing(channel("u12"))
                compose.waitForIdle()
                // Both halves of the press, or Android would change the device's own volume.
                for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                    compose.runOnUiThread {
                        assertTrue("$code $action", compose.activity.dispatchKeyEvent(KeyEvent(action, code)))
                    }
                }
            }
            assertEquals("$open", listOf("mute", "togglePause", "resume", "pause"), events - "drawer")
            playback = PlaybackState.Playing(channel("u12"))
            compose.waitForIdle()
            if (open != null) press(Key.Back)
        }
    }

    @Test
    fun finger_pausesAndMutesFromTheMenu() {
        showPlayer(remote = false)
        tapVideo(0.8f)
        compose.onNodeWithText("Ses açık").assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithText("Ayarlar").assertIsDisplayed()
        compose.onNodeWithText("Duraklat").assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithText("Devam Et").performClick()
        assertEquals(listOf("mute", "togglePause", "RESUME"), events)
    }

    // ------------------------------------------------------ Player messages

    @Test
    fun failedAndPaused_haveFocusableButtonsAndKeepTheKeyMap() {
        playback = PlaybackState.Failed(
            channel("u12"),
            FailureReason.ALL_STREAMS_FAILED,
            listOf(PlaybackAction.RETRY, PlaybackAction.NEXT_CHANNEL),
        )
        showPlayer()
        compose.mainClock.advanceTimeBy(30_000)
        infoBar().assertIsDisplayed()
        focused("Tekrar Dene")
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        focused("Sonraki Kanal")
        press(Key.DirectionCenter)
        press(Key.DirectionUp)
        assertEquals(listOf("RETRY", "NEXT_CHANNEL", "next"), events)

        press(Key.DirectionRight) // Past the last button: the menu.
        focused("Oynat")
        press(Key.Back)
        focused("Tekrar Dene")
        press(Key.DirectionLeft) // Past the first one: the channels.
        focused("Ulusal 12")
        press(Key.Back)

        playback = PlaybackState.Paused(channel("u12"))
        compose.waitForIdle()
        focused("Devam Et")
        press(Key.DirectionCenter)
        assertEquals("RESUME", events.last())

        playback = PlaybackState.Failed(channel("u12"), FailureReason.OFFLINE, listOf(PlaybackAction.RETRY))
        compose.waitForIdle()
        focused("Tekrar Dene")
        compose.onNodeWithText("Sonraki Kanal").assertDoesNotExist()

        // Once it plays, the root has the keys back.
        playback = PlaybackState.Playing(channel("u12"))
        compose.waitForIdle()
        press(Key.DirectionDown)
        assertEquals("previous", events.last())
    }

    @Test
    fun remoteAfterFinger_findsTheButtonsAgain() {
        playback = PlaybackState.Failed(channel("u12"), FailureReason.OFFLINE, listOf(PlaybackAction.RETRY))
        inputMode = FakeInputMode(InputMode.Touch)
        showPlayer()
        compose.onNodeWithText("Tekrar Dene").assertIsNotFocused()
        compose.onRoot().performTouchInput { click(Offset(width * 0.9f, height * 0.1f)) }
        compose.onNodeWithText("Kalite").assertIsDisplayed().assertIsNotFocused()

        inputMode?.inputMode = InputMode.Keyboard
        compose.waitForIdle()
        focused("Oynat")
        press(Key.Back)
        focused("Tekrar Dene")

        // Too short to be seen as a change, but the button has lost the focus all the same.
        compose.runOnUiThread {
            for (mode in listOf(InputMode.Touch, InputMode.Keyboard)) {
                inputMode?.inputMode = mode
                Snapshot.sendApplyNotifications()
            }
        }
        compose.waitForIdle()
        focused("Tekrar Dene")
    }

    @Test
    fun openPanel_hidesInfoBarAndExitDialogBlocksKeys() {
        showPlayer()
        infoBar().assertIsDisplayed()
        press(Key.Back)
        compose.onNodeWithTag(EXIT_DIALOG_TAG).assertIsDisplayed()
        focused("Kal")
        press(Key.Back)
        compose.onNodeWithTag(EXIT_DIALOG_TAG).assertDoesNotExist()
        press(Key.DirectionLeft)
        infoBar().assertDoesNotExist()
        assertFalse("exit" in events)
    }

    @Test
    fun retrying_isAnnouncedWithoutTakingTheKeys() {
        playback = PlaybackState.Retrying(channel("u12"))
        showPlayer()
        compose.onNodeWithText("Kanal açılıyor, lütfen bekleyin...").assertIsDisplayed()
        press(Key.DirectionUp)
        assertEquals(listOf("next"), events)
    }

    // -------------------------------------------------------------- PR-2

    @Test
    fun numberKeys_zapToOrderedFavoriteWithOsd_andShowEmptySlotOsd() {
        favorites = setOf("u0", "u2")
        compose.mainClock.autoAdvance = false
        showPlayer()
        nextFrame()

        press(Key.One)
        assertEquals(listOf("zap u0"), events)
        compose.onNodeWithTag(NUMBER_OSD_TAG).assertIsDisplayed().assert(hasText("1 · Ulusal 0"))
        compose.mainClock.advanceTimeBy(2_100)
        nextFrame()
        compose.onNodeWithTag(NUMBER_OSD_TAG).assertDoesNotExist()

        press(Key.Five)
        assertEquals(listOf("zap u0"), events) // Unchanged channel.
        compose.onNodeWithTag(NUMBER_OSD_TAG).assertIsDisplayed().assert(hasText("Favori 5 boş"))
    }

    @Test
    fun cornerClock_showsAlongsideMutedBadgeWithoutCollision() {
        showClock = true
        muted = true
        showPlayer()
        val clockBounds = compose.onNodeWithTag(CLOCK_BADGE_TAG).assertIsDisplayed()
            .run { fetchSemanticsNode().boundsInRoot }
        val mutedBounds = badge().assertIsDisplayed()
            .run { fetchSemanticsNode().boundsInRoot }
        assertTrue("clock sits cleanly to the left of muted badge", clockBounds.right <= mutedBounds.left)
    }

    // ----------------------------------------------- Finger instead of remote

    @Test
    fun finger_canAlwaysLeaveTvMode() {
        showPlayer(remote = false)
        tapVideo(0.8f)
        compose.onNodeWithText("Ayarlar").assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithText("Tablet ve Telefon").performClick()
        compose.onNodeWithText("Otomatik").performClick()
        assertEquals(listOf("mode TOUCH", "mode AUTO"), events)
        compose.onNodeWithText("Geri").performClick()
        compose.onNodeWithText("Arayüz Modu").assertDoesNotExist()
    }

    @Test
    fun finger_usesDrawerAndMenu() {
        showPlayer(remote = false)
        tapVideo(0.2f)
        compose.onNodeWithText("Haber").performClick()
        compose.onNodeWithText("Haber 2").performClick()
        assertEquals(listOf("drawer", "zap h2"), events)

        tapVideo(0.2f)
        tapVideo(0.9f) // Beside the drawer: closes it.
        compose.onNodeWithText("İzleniyor").assertDoesNotExist()

        tapVideo(0.9f)
        compose.onNodeWithText("Kalite").performClick()
        compose.onNodeWithText("Az internet (480p)").performClick()
        compose.onNodeWithText("Görüntü").performClick()
        compose.onNodeWithText("Doldur").assertIsDisplayed()
        compose.onNodeWithText("Favorilere ekle").performClick()
        compose.onNodeWithText("Tema").performClick()
        compose.onNodeWithText("Sistem").performClick()
        tapVideo(0.1f)
        compose.onNodeWithText("Kalite").assertDoesNotExist()
        assertEquals(listOf("quality P480", "aspect", "favorite h2", "theme SYSTEM"), events.drop(3))
    }

    // ------------------------------------------------------------ Settings

    @Test
    fun settings_reachEveryOptionWithTheRemote() {
        settings = settings.copy(externalM3uEnabled = true)
        openSettings()
        pressUntilFocused(Key.DirectionRight, "English")
        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        pressUntilFocused(Key.DirectionLeft, "Açık")
        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        pressUntilFocused(Key.DirectionDown, "Listeyi Şimdi Yenile")
        press(Key.DirectionCenter)
        pressUntilFocused(Key.DirectionDown, "Harici listeyi kullan")
        press(Key.DirectionCenter)
        pressUntilFocused(Key.DirectionDown, "Varsayılanlara Sıfırla")
        pressUntilFocused(Key.DirectionUp, "Tablet ve Telefon", "Otomatik", "✓ TV Box")
        pressUntilFocused(Key.DirectionLeft, "Otomatik")
        press(Key.DirectionCenter)
        assertEquals(listOf("language ENGLISH", "theme LIGHT", "refresh", "external false", "mode AUTO"), events)
        pressUntilFocused(Key.DirectionUp, "Geri")
        press(Key.DirectionCenter)
        compose.onNodeWithText("Arayüz Modu").assertDoesNotExist()
        press(Key.DirectionUp)
        assertEquals("next", events.last())
    }

    @Test
    fun settings_newLanguageAppliesAtOnce_andTheFocusStays() {
        openSettings()
        pressUntilFocused(Key.DirectionRight, "English")
        language = AppLanguage.ENGLISH
        settings = settings.copy(language = AppLanguage.ENGLISH)
        compose.waitForIdle()
        focused("✓ English")
        compose.onNodeWithText("Interface Mode").assertExists()
        pressUntilFocused(Key.DirectionUp, "Back")
    }

    @Test
    fun settings_editAddressWithTheRemote() {
        openSettings()
        pressUntilFocused(Key.DirectionDown, "Adresi Değiştir")
        press(Key.DirectionCenter)
        val field = compose.onNode(hasSetTextAction())
        field.assertIsFocused()
        field.performTextReplacement("http://yanlis")
        press(Key.DirectionUp)
        field.assertIsFocused()
        press(Key.DirectionDown) // The arrow keys leave the text field.
        focused("Kaydet")
        press(Key.DirectionCenter)
        assertEquals(listOf("remote http://yanlis"), events)

        settings = settings.copy(remoteUrlRejected = true)
        focused("Adresi Değiştir")
        compose.onNodeWithText("Adres geçersiz. https:// ile başlamalı.").assertExists()
        press(Key.DirectionCenter)
        compose.onNode(hasSetTextAction() and hasText("http://yanlis")).assertExists() // Not typed for nothing.
        press(Key.Back)
        focused("Adresi Değiştir")
        assertEquals(1, events.size)
    }

    @Test
    fun settings_resetStartsOnCancel() {
        openSettings()
        pressUntilFocused(Key.DirectionDown, "Varsayılanlara Sıfırla")
        press(Key.DirectionCenter)
        compose.onNodeWithText("Favori kanallarınız silinmez.", substring = true).assertIsDisplayed()
        focused("Vazgeç")
        press(Key.DirectionCenter)
        focused("Varsayılanlara Sıfırla")
        assertEquals(emptyList<String>(), events)
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        focused("Evet, sıfırla")
        press(Key.DirectionCenter)
        assertEquals(listOf("reset"), events)
    }

    @Test
    fun settings_workWithAFinger() {
        openSettings(remote = false)
        compose.onNodeWithText("Listeyi Şimdi Yenile").performScrollTo().performClick()
        compose.onNodeWithText("Harici listeyi kullan").performScrollTo().performClick()
        compose.onNodeWithText("Adresi Değiştir").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("https://b.example/c.json")
        compose.onNodeWithText("Kaydet").performClick()
        compose.onNode(hasText("Varsayılanlara Sıfırla") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Evet, sıfırla").performClick()
        assertEquals(listOf("refresh", "external true", "remote https://b.example/c.json", "reset"), events)
    }

    // ------------------------------------------------------------- Helpers

    private fun showPlayer(remote: Boolean = true) {
        if (remote) useRemote()
        compose.setContent {
            CompositionLocalProvider(LocalInputModeManager provides (inputMode ?: LocalInputModeManager.current)) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    LocalizedContent(language) { Player() }
                }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun Player() {
        SadeTvTvTheme(theme, largeUi = largeUi) {
            val visible = when (category) {
                "ulusal" -> national
                "haber" -> if (newsEmpty) emptyList() else news
                else -> emptyList()
            }.map { it.copy(isFavorite = it.id in favorites) }
            val all = (national + news + ui("s1", "Sözcü TV")).map { it.copy(isFavorite = it.id in favorites) }
            val channel = all.first { it.id == current }
            TvPlayerScreen(
                state = PlayerUiState(
                    playback, channel.onAir(), national, PlaybackMode.TV, quality, aspect,
                    QualityPolicy.TV, muted, largeUiMode = largeUi, showClockOverlay = showClock,
                ),
                home = HomeUiState(false, CATEGORIES, category, visible, all),
                schedule = scheduleOverride ?: scheduleFor?.let { ScheduleUi(it, programs(it)) },
                themeMode = theme,
                actions = playerActions,
                video = { },
                settings = { refocus, onClose ->
                    TvSettingsScreen(
                        settings.copy(themeMode = theme, largeUiMode = largeUi, showClockOverlay = showClock),
                        settingsActions(onClose),
                        refocus,
                    )
                },
                clock = { now },
            )
        }
    }

    private val playerActions = object : TvPlayerActions {
        override fun onPrevious() { events += "previous" }
        override fun onNext() { events += "next" }
        override fun onZap(channelId: String) {
            events += "zap $channelId"
            current = channelId
        }
        override fun onSelectQuality(quality: VideoQuality) {
            events += "quality $quality"
            this@TvScreensTest.quality = quality
        }
        override fun onCycleAspectMode() {
            events += "aspect"
            aspect = aspect.next()
        }
        override fun onSelectAspectMode(mode: AspectMode) {
            events += "aspect $mode"
            aspect = mode
        }
        override fun onTogglePause() {
            events += "togglePause"
            playback = PlaybackState.Paused(channel(current), byUser = true)
        }
        override fun onPause() { events += "pause" }
        override fun onResume() { events += "resume" }
        override fun onToggleMute() {
            events += "mute"
            muted = !muted
        }
        override fun onToggleFavorite(channelId: String) {
            events += "favorite $channelId"
            favorites = favorites + channelId
        }
        override fun onPlaybackAction(action: PlaybackAction) { events += action.name }
        override fun onExit() { events += "exit" }
        override fun onSelectCategory(categoryId: String) { category = categoryId }
        override fun onOpenDrawer() {
            events += "drawer"
            category = if (current.startsWith("u")) "ulusal" else "haber"
        }
        override fun onShowSchedule(channelId: String?) { scheduleFor = channelId }
        override fun onThemeMode(mode: ThemeMode) {
            events += "theme $mode"
            theme = mode
        }
    }

    private fun settingsActions(onClose: () -> Unit) = object : SettingsActions {
        override fun onLanguage(language: AppLanguage) { events += "language $language" }
        override fun onThemeMode(mode: ThemeMode) = playerActions.onThemeMode(mode)
        override fun onUiMode(mode: UiMode) { events += "mode $mode" }
        override fun onLargeUiMode(enabled: Boolean) {
            events += "largeUi $enabled"
            largeUi = enabled
        }
        override fun onShowClockOverlay(enabled: Boolean) {
            events += "clock $enabled"
            showClock = enabled
        }
        override fun onSaveRemoteUrl(url: String) { events += "remote $url" }
        override fun onRefresh() { events += "refresh" }
        override fun onExternalEnabled(enabled: Boolean) { events += "external $enabled" }
        override fun onSaveExternalUrl(url: String) { events += "m3u $url" }
        override fun onReset() { events += "reset" }
        override fun onExit() = onClose()
    }

    private fun openSettings(remote: Boolean = true) {
        showPlayer(remote)
        tapVideo(0.8f)
        compose.onNodeWithText("Ayarlar").performClick()
        if (remote) useRemote() // The taps above switched to finger mode.
        compose.waitForIdle()
        if (!remote) return
        if (focusedCount("✓ Cihazın dili") == 0) press(Key.DirectionDown)
        focused("✓ Cihazın dili")
    }

    private fun loseFocusToFinger() {
        compose.runOnUiThread { compose.activity.currentFocus?.clearFocus() }
        inputMode?.inputMode = InputMode.Touch
        compose.waitForIdle()
        inputMode?.inputMode = InputMode.Keyboard
        compose.waitForIdle()
        if (compose.onAllNodes(isFocused() and hasClickAction()).fetchSemanticsNodes().isEmpty()) press(Key.DirectionDown)
    }

    private fun openSearch() {
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        press(Key.DirectionUp)
        focused("Ara")
        press(Key.DirectionCenter)
    }

    /** A key of the search keypad; the query above it may show the same letter. */
    private fun key(text: String) = compose.onNode(hasText(text) and hasClickAction())

    private fun query() = compose.onNodeWithTag(SEARCH_QUERY_TAG)

    private fun press(key: Key) {
        if (key == Key.Back) {
            // The real key, not the dispatcher: Compose sees it first and may use it to move the focus.
            compose.runOnUiThread {
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
            }
        } else {
            compose.onRoot().performKeyInput { pressKey(key) }
        }
        nextFrame()
    }

    /** With the clock stopped, state changes made by a key still have to be composed. */
    private fun nextFrame() {
        compose.waitForIdle()
        if (!compose.mainClock.autoAdvance) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
    }

    private fun focusedCount(text: String) =
        compose.onAllNodes(hasText(text) and isFocused()).fetchSemanticsNodes().size

    private fun pressUntilFocused(key: Key, vararg texts: String) {
        repeat(25) {
            if (texts.any { focusedCount(it) > 0 }) return
            press(key)
        }
        throw AssertionError("${texts.toList()} not reached with $key")
    }

    /** The only focused element, which must show [text]. */
    private fun focused(text: String) = compose.onNode(isFocused()).also { node ->
        node.assert(hasText(text))
    }

    private fun focusedTab(name: String) = focused(name).assertIsSelected()

    private fun badge() = compose.onNodeWithTag(MUTED_BADGE_TAG)

    private fun infoBar() = compose.onNodeWithTag(INFO_BAR_TAG)

    private fun progress() = compose.onNodeWithTag(PROGRAM_PROGRESS_TAG)

    private fun panel() = compose.onNodeWithTag(SCHEDULE_PANEL_TAG)

    private fun inPanel(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(SCHEDULE_PANEL_TAG)))

    private fun openPanel() { press(Key.DirectionLeft); press(Key.DirectionRight) }

    private fun tapVideo(xFraction: Float) {
        compose.onRoot().performTouchInput { click(Offset(width * xFraction, height * 0.45f)) }
        compose.waitForIdle()
    }

    private companion object {
        const val MINUTE = 60_000L
        val START = Instant.parse("2026-12-27T17:00:00Z").toEpochMilli()
        val CATEGORIES = listOf(
            CategoryUi("favoriler", null), CategoryUi("ulusal", "Ulusal"), CategoryUi("haber", "Haber"),
        )

        fun channel(id: String) = Channel(id, id, "ulusal")
        fun ui(id: String, name: String) =
            ChannelUi(id, name, null, "Program $id", "Sonraki $id", isFavorite = false)
    }
}

private class FakeInputMode(initial: InputMode) : InputModeManager {
    override var inputMode by mutableStateOf(initial)
    override fun requestInputMode(inputMode: InputMode) = false
}
