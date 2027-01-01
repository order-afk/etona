package com.orderafk.sadetv.ui.touch

import android.content.pm.ActivityInfo
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.orderafk.sadetv.data.channels.Channel
import com.orderafk.sadetv.data.settings.AppLanguage
import com.orderafk.sadetv.data.settings.AspectMode
import com.orderafk.sadetv.data.settings.ThemeMode
import com.orderafk.sadetv.data.settings.UiMode
import com.orderafk.sadetv.data.settings.VideoQuality
import com.orderafk.sadetv.player.FailureReason
import com.orderafk.sadetv.player.PlaybackAction
import com.orderafk.sadetv.player.PlaybackState
import com.orderafk.sadetv.player.QualityPolicy
import com.orderafk.sadetv.ui.CLOCK_BADGE_TAG
import com.orderafk.sadetv.ui.CategoryUi
import com.orderafk.sadetv.ui.ChannelUi
import com.orderafk.sadetv.ui.HomeUiState
import com.orderafk.sadetv.ui.LocalizedContent
import com.orderafk.sadetv.ui.MUTED_BADGE_TAG
import com.orderafk.sadetv.ui.PlayerActions
import com.orderafk.sadetv.ui.PlayerUiState
import com.orderafk.sadetv.ui.RefreshStatus
import com.orderafk.sadetv.ui.SettingsActions
import com.orderafk.sadetv.ui.SettingsUiState
import com.orderafk.sadetv.ui.onEmptyActivity
import com.orderafk.sadetv.ui.theme.SadeTvTheme
import com.orderafk.sadetv.ui.useRemote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Renders the stateless screens with fixed state and records what they ask for. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
class TouchScreensTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val rules: RuleChain = compose.onEmptyActivity()

    private val events = mutableListOf<String>()
    private val channels = List(6) {
        ChannelUi("c$it", "Kanal $it", null, now = "Program $it".takeIf { _ -> it != 1 }, "Sonraki $it", it == 0)
    }

    // ---------------------------------------------------------------- Home

    @Test
    fun home_landscapeTablet_showsFourColumnsAndProgramLine() {
        showHome(HomeUiState(false, CATEGORIES, "ulusal", channels))
        assertEquals(4, columnsOnScreen())
        compose.onNodeWithText("Şu an: Program 0").assertIsDisplayed()
        compose.onNodeWithText("Şu an: Program 1").assertDoesNotExist()
        compose.onNodeWithText("Ulusal").assertIsSelected().assertHeightIsAtLeast(56.dp)

        compose.onNodeWithText("Kanal 2").performClick()
        compose.onNodeWithText("Favoriler").performClick()
        compose.onNodeWithContentDescription("Koyu görünüme geç").assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithContentDescription("Ayarlar").assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("open c2", "category favoriler", "theme", "settings"), events)
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-port-mdpi")
    fun home_portraitTablet_showsThreeColumns() {
        showHome(HomeUiState(false, CATEGORIES, "ulusal", channels))
        assertEquals(3, columnsOnScreen())
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun home_phone_showsTwoColumns() {
        showHome(HomeUiState(false, CATEGORIES, "ulusal", channels))
        assertEquals(2, columnsOnScreen())
    }

    @Test
    fun home_withoutFavorites_explainsHowToAddOne() {
        showHome(HomeUiState(false, CATEGORIES, "favoriler", emptyList()))
        compose.onNodeWithText("Henüz favori kanalınız yok.\nBir kanalı açıp yıldız düğmesine basın.")
            .assertIsDisplayed()
    }

    @Test
    fun homeSearch_filtersAllChannelsAndRestoresTheTab() {
        val all = channels + ChannelUi("s", "Sözcü TV", null, "Ana Haber", null, false)
        showHome(HomeUiState(false, CATEGORIES, "ulusal", channels, all))
        searchField().assertDoesNotExist()
        compose.onNodeWithContentDescription("Kanal ara").assertHeightIsAtLeast(56.dp).performClick()
        searchField().assertHeightIsAtLeast(56.dp).assertIsFocused()
        compose.onNodeWithContentDescription("Yazıyı sil").assertDoesNotExist()
        compose.onNodeWithText("Ulusal").assertIsSelected() // Nothing typed yet: nothing changes.
        compose.onNodeWithText("Kanal 0").assertIsDisplayed()

        searchField().performTextInput("soz")
        compose.onNodeWithText("Sözcü TV").assertIsDisplayed()
        compose.onNodeWithText("Şu an: Ana Haber").assertIsDisplayed()
        compose.onNodeWithText("Kanal 0").assertDoesNotExist()
        compose.onNodeWithText("Ulusal").assertDoesNotExist()

        compose.onNodeWithContentDescription("Yazıyı sil").assertHeightIsAtLeast(48.dp).performClick()
        searchField().assertIsDisplayed().assert(hasText(""))
        compose.onNodeWithText("Ulusal").assertIsSelected()
        compose.onNodeWithText("Kanal 0").assertIsDisplayed()

        searchField().performTextInput("xyz")
        compose.onNodeWithText("Aradığınız kanal bulunamadı.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Aramayı kapat").assertHeightIsAtLeast(56.dp).performClick()
        searchField().assertDoesNotExist()
        compose.onNodeWithText("Ulusal").assertIsSelected()
        compose.onNodeWithText("Kanal 0").assertIsDisplayed()

        compose.onNodeWithContentDescription("Kanal ara").performClick()
        searchField().performTextInput("360") // Starts empty again.
        compose.onNodeWithText("Aradığınız kanal bulunamadı.").assertIsDisplayed()
        pressBack()
        searchField().assertDoesNotExist()
        assertTrue(events.isEmpty())

        compose.onNodeWithContentDescription("Kanal ara").performClick()
        searchField().performTextInput("SÖZCÜ")
        compose.onNodeWithText("Şu an: Ana Haber").performClick()
        assertEquals(listOf("open s"), events)
    }

    /** Where the user was in the tab must not be lost by a search. */
    @Test
    fun homeSearch_keepsTheScrollPositionOfTheTab() {
        val many = List(80) { ChannelUi("m$it", "Uzun $it", null, null, null, false) }
        showHome(HomeUiState(false, CATEGORIES, "ulusal", many, many))
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(60)
        compose.onNodeWithText("Uzun 60").assertIsDisplayed()
        compose.onNodeWithContentDescription("Kanal ara").performClick()
        searchField().performTextInput("uzun 7")
        compose.onNodeWithText("Uzun 7").assertIsDisplayed()
        compose.onNodeWithContentDescription("Aramayı kapat").performClick()
        compose.onNodeWithText("Uzun 60").assertIsDisplayed()
    }

    // -------------------------------------------------------------- Player

    @Test
    fun player_picturePanelSetsShapeAndQualityAndStaysOpen() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        controls("Görüntü ve kalite").assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithText("Sığdır").assertIsSelected()
        for (shape in listOf("Doldur", "Esnet", "Sığdır")) {
            compose.onNodeWithText(shape).assertHeightIsAtLeast(56.dp).performClick()
            compose.onNodeWithText(shape).assertIsSelected()
        }
        compose.onNodeWithText("Az internet (480p)").performClick()
        assertEquals(2, compose.onAllNodes(hasText("Kapat")).fetchSemanticsNodes().size)
        assertEquals(listOf("aspect ZOOM", "aspect FILL", "aspect FIT", "quality P480"), events)
        pressBack()
        assertEquals(1, compose.onAllNodes(hasText("Kapat")).fetchSemanticsNodes().size)
        assertFalse("exit" in events)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun player_picturePanelScrollsOnALowScreen() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        controls("Görüntü ve kalite").performClick()
        compose.onNodeWithText("En az internet (360p)").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(listOf("quality P360"), events)
    }

    @Test
    fun player_starShowsAndNamesTheNewState() {
        compose.mainClock.autoAdvance = false
        showPlayer(PlaybackState.Playing(CHANNEL))
        nextFrame()
        controls("Favorilerden çıkar").assertHeightIsAtLeast(56.dp).performClick()
        nextFrame()
        nextFrame()
        compose.onNodeWithText("Favorilerden çıkarıldı").assertIsDisplayed()
        controls("Favorilere ekle").performClick() // Quickly again: the notice names the final state.
        nextFrame()
        nextFrame()
        compose.onNodeWithText("Favorilere eklendi").assertIsDisplayed()
        compose.onNodeWithText("Favorilerden çıkarıldı").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(2_500)
        nextFrame()
        compose.onNodeWithText("Favorilere eklendi").assertDoesNotExist()
    }

    @Test
    fun player_starNoticeDoesNotFollowToTheNextChannel() {
        compose.mainClock.autoAdvance = false
        showPlayer(PlaybackState.Playing(CHANNEL))
        nextFrame()
        controls("Favorilerden çıkar").performClick()
        nextFrame()
        nextFrame()
        compose.onNodeWithText("Favorilerden çıkarıldı").assertIsDisplayed()
        current = channels[2].copy(isFavorite = true)
        nextFrame()
        nextFrame()
        compose.onNodeWithText("Favorilere eklendi").assertDoesNotExist()
        compose.onNodeWithText("Favorilerden çıkarıldı").assertDoesNotExist()
    }

    @Test
    fun player_withoutAChannelHasTheGearButNoStar() {
        current = null
        showPlayer(PlaybackState.Idle)
        controls("Favorilere ekle").assertDoesNotExist()
        controls("Favorilerden çıkar").assertDoesNotExist()
        controls("Görüntü ve kalite").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun player_phoneUpright_givesTheChannelTextsAndTheNoticeTheirOwnLines() {
        compose.mainClock.autoAdvance = false
        showPlayer(PlaybackState.Playing(CHANNEL))
        nextFrame()
        val buttons = compose.onNodeWithTag(PLAYER_BACK_TAG).assertIsDisplayed().getUnclippedBoundsInRoot()
        val name = compose.onNodeWithText("Kanal 0").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Below the buttons", name.top >= buttons.bottom)

        controls("Favorilerden çıkar").performClick()
        nextFrame()
        nextFrame()
        val lastLine = compose.onNodeWithText("Sonra: Sonraki 0").getUnclippedBoundsInRoot()
        val notice = compose.onNodeWithText("Favorilerden çıkarıldı").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Below the texts", notice.top >= lastLine.bottom)
    }

    private val bottomButtons = listOf("Önceki", "Duraklat", "Sonraki", "Sesi kapat", "Kanal Listesi")

    private fun rowSizes() = bottomButtons
        .map { controls(it).assertIsDisplayed().assertHeightIsAtLeast(56.dp).getUnclippedBoundsInRoot().top }
        .groupBy { it }.values.map { it.size }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun player_phoneUpright_showsThreeAndTwoButtons() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        assertEquals(listOf(3, 2), rowSizes())
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun player_smallPhoneSideways_showsOneRowWithFullLabels() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        assertEquals(listOf(5), rowSizes())
        compose.onNodeWithText("Kanal Listesi").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun player_largeSystemFont_keepsEveryButton() {
        fontScale = 1.5f
        showPlayer(PlaybackState.Playing(CHANNEL))
        assertEquals(listOf(3, 2), rowSizes())
    }

    @Test
    fun player_pauseButtonFollowsThePlayback() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        controls("Duraklat").assertHeightIsAtLeast(56.dp).performClick()
        playback = PlaybackState.Paused(CHANNEL, byUser = true)
        controls("Duraklat").assertDoesNotExist()
        controls("Oynat").assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("togglePause", "togglePause"), events)
    }

    @Test
    fun player_mutedIsShownOnTheButton_andAsABadgeOnceTheControlsHide() {
        compose.mainClock.autoAdvance = false
        showPlayer(PlaybackState.Playing(CHANNEL))
        compose.onNodeWithText("Ses açık").assertIsDisplayed()
        controls("Sesi kapat").assertHeightIsAtLeast(56.dp).performClick()
        nextFrame()
        controls("Sesi aç").assertIsDisplayed()
        compose.onNodeWithTag(MUTED_BADGE_TAG).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(5_000)
        nextFrame()
        controls("Sesi aç").assertDoesNotExist()
        compose.onNodeWithTag(MUTED_BADGE_TAG).assertIsDisplayed()

        tapVideo()
        compose.onNodeWithTag(MUTED_BADGE_TAG).assertDoesNotExist()
        controls("Sesi aç").performClick()
        nextFrame()
        compose.mainClock.advanceTimeBy(5_000)
        nextFrame()
        compose.onNodeWithTag(MUTED_BADGE_TAG).assertDoesNotExist()
        assertEquals(listOf("mute", "mute"), events)
    }

    @Test
    fun player_overlayHidesAfterFourSecondsAndReturnsOnTap() {
        compose.mainClock.autoAdvance = false
        showPlayer(PlaybackState.Playing(CHANNEL))
        compose.mainClock.advanceTimeBy(3_500)
        controls("Önceki").assertIsDisplayed()

        controls("Sonraki").performClick() // Restarts the four seconds.
        nextFrame()
        compose.mainClock.advanceTimeBy(3_500)
        controls("Önceki").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_000)
        controls("Önceki").assertDoesNotExist()

        tapVideo()
        controls("Önceki").assertIsDisplayed()
        tapVideo()
        controls("Önceki").assertDoesNotExist()
        assertEquals(listOf("next"), events)
    }

    @Test
    fun player_controlsReachTheirActions() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        controls("Önceki").assertHeightIsAtLeast(56.dp).performClick()
        controls("Favorilerden çıkar").performClick()

        controls("Kanal Listesi").performClick()
        compose.onNodeWithText("Kanal 3").performClick()
        assertEquals(1, compose.onAllNodes(hasText("Kapat")).fetchSemanticsNodes().size)

        controls("Görüntü ve kalite").performClick()
        compose.onNodeWithText("Otomatik (önerilen)").assertExists()
        compose.onNodeWithText("1080p", substring = true).assertDoesNotExist()
        compose.onNodeWithText("480p", substring = true).performClick()
        compose.onAllNodes(hasText("Kapat"))[1].performClick()

        compose.onNodeWithText("Kanallar").assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("previous", "favorite c0", "zap c3", "quality P480", "exit"), events)
    }

    @Test
    fun player_offersWhatTheDeviceCanShow() {
        policy = QualityPolicy.touch(maxHeight = 1080, autoMaxHeight = 1080)
        showPlayer(PlaybackState.Playing(CHANNEL))
        controls("Görüntü ve kalite").performClick()
        compose.onNodeWithText("Otomatik (önerilen)").assertExists()
        compose.onNodeWithText("En net (1440p)").assertDoesNotExist()
        compose.onNodeWithText("Çok net (1080p)").performClick()
        assertEquals(listOf("quality P1080"), events)
    }

    @Test
    fun player_backClosesThePanelFirst() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        controls("Kanal Listesi").performClick()
        pressBack()
        assertEquals(1, compose.onAllNodes(hasText("Kapat")).fetchSemanticsNodes().size)
        assertTrue(events.isEmpty())
        pressBack()
        assertEquals(listOf("exit"), events)
    }

    @Test
    fun player_pausedAndFailed_keepButtonsOnScreen() {
        showPlayer(PlaybackState.Paused(CHANNEL))
        compose.mainClock.advanceTimeBy(30_000)
        controls("Önceki").assertIsDisplayed()
        compose.onNodeWithText("Devam Et").assertHeightIsAtLeast(56.dp).performClick()

        playback = PlaybackState.Failed(
            CHANNEL,
            FailureReason.ALL_STREAMS_FAILED,
            listOf(PlaybackAction.RETRY, PlaybackAction.NEXT_CHANNEL),
        )
        compose.onNodeWithText("Tekrar Dene").assertIsDisplayed().performClick()
        compose.onNodeWithText("Sonraki Kanal").assertIsDisplayed().performClick()
        assertEquals(listOf("RESUME", "RETRY", "NEXT_CHANNEL"), events)
    }

    @Test
    fun player_keepsScreenOnOnlyWhileThereIsSomethingToWatch() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        compose.waitForIdle()
        assertTrue(keepsScreenOn())
        playback = PlaybackState.Paused(CHANNEL)
        compose.waitForIdle()
        assertEquals(false, keepsScreenOn())
        playback = PlaybackState.Retrying(CHANNEL)
        compose.waitForIdle()
        assertTrue(keepsScreenOn())
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun fullscreen_buttonStandsInTheCornerOfThePicture() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val pictureHeight = screen.width * 9f / 16f
        val button = compose.onNodeWithText("Tam ekran").assertIsDisplayed().assertHeightIsAtLeast(56.dp)
            .getUnclippedBoundsInRoot()
        assertTrue("On the picture", button.top > (screen.height - pictureHeight) / 2)
        assertTrue("On the picture", button.bottom < (screen.height + pictureHeight) / 2)
        assertEquals(12f, (screen.right - button.right).value, 1f)
        tapVideo()
        compose.onNodeWithText("Tam ekran").assertDoesNotExist() // With the other controls.
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun fullscreen_buttonStaysAboveTheBottomBar() {
        fontScale = 1.5f
        aspect = AspectMode.ZOOM // The picture reaches the bottom of the window.
        showPlayer(PlaybackState.Playing(CHANNEL))
        val button = compose.onNodeWithText("Tam ekran").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(button.bottom <= controls("Önceki").getUnclippedBoundsInRoot().top)
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun fullscreen_turnsThePictureAndBackAgain() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
        val waysBack = listOf(
            { compose.onNodeWithText("Küçült").performClick(); Unit },
            { compose.onNodeWithTag(PLAYER_BACK_TAG).performClick(); Unit },
            { pressBack() },
        )
        for (back in waysBack) {
            enlarge()
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, orientation())
            back()
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
            assertFalse("Still in the player", "exit" in events)
        }
        pressBack()
        assertEquals(listOf("exit"), events)
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun fullscreen_backClosesThePanelFirst() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        enlarge()
        controls("Görüntü ve kalite").performClick()
        pressBack()
        assertEquals(1, compose.onAllNodes(hasText("Kapat")).fetchSemanticsNodes().size)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, orientation())
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun fullscreen_staysAcrossChannelsAndEndsWithThePlayer() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        enlarge()
        current = channels[2]
        playback = PlaybackState.Paused(CHANNEL)
        compose.waitForIdle()
        playback = PlaybackState.Playing(CHANNEL)
        compose.waitForIdle()
        compose.onNodeWithText("Küçült").assertIsDisplayed()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, orientation())
        playerShown = false
        compose.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun fullscreen_isOfferedOnlyWithAPictureOnAir() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        val without = listOf(
            PlaybackState.Idle,
            PlaybackState.Connecting(CHANNEL),
            PlaybackState.Retrying(CHANNEL),
            PlaybackState.Paused(CHANNEL),
            PlaybackState.Failed(CHANNEL, FailureReason.OFFLINE, listOf(PlaybackAction.RETRY)),
        )
        for (state in without) {
            playback = state
            compose.waitForIdle()
            compose.onNodeWithText("Tam ekran").assertDoesNotExist()
        }
        playback = PlaybackState.Rebuffering(CHANNEL)
        compose.waitForIdle()
        compose.onNodeWithText("Tam ekran").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun fullscreen_isNotOfferedSideways() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        controls("Önceki").assertIsDisplayed()
        compose.onNodeWithText("Tam ekran").assertDoesNotExist()
        compose.onNodeWithText("Küçült").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun fullscreen_isNotOfferedInSplitScreen() {
        shadowOf(compose.activity).setInMultiWindowMode(true)
        showPlayer(PlaybackState.Playing(CHANNEL))
        controls("Önceki").assertIsDisplayed()
        compose.onNodeWithText("Tam ekran").assertDoesNotExist()
    }

    // ------------------------------------------------------------ Settings

    @Test
    fun settings_reportChoicesAndConfirmReset() {
        showSettings(SettingsUiState(remoteConfigUrl = "https://a.example/channels.json"))
        compose.onNodeWithText("Sistem").assertIsSelected()
        compose.onNodeWithText("Koyu").assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithText("TV Box").performScrollTo().performClick()
        compose.onNodeWithText("https://a.example/channels.json").performScrollTo()
            .performTextReplacement("https://b.example/x.json")
        compose.onNodeWithText("Kaydet").performScrollTo().performClick()
        compose.onNodeWithText("Listeyi Şimdi Yenile").performScrollTo().performClick()
        compose.onNodeWithText("Harici listeyi kullan").performScrollTo().performClick()
        val before = listOf("theme DARK", "mode TV", "remote https://b.example/x.json", "refresh", "external true")
        assertEquals(before, events)

        val reset = hasText("Varsayılanlara Sıfırla") and hasClickAction()
        compose.onNode(reset).performScrollTo().performClick()
        compose.onNodeWithText("Vazgeç").performClick()
        assertEquals(before, events)
        compose.onNode(reset).performClick()
        compose.onNodeWithText("Evet, sıfırla").performClick()
        assertEquals(before + "reset", events)
    }

    @Test
    fun settings_showPlainTurkishFeedback() {
        showSettings(
            SettingsUiState(
                remoteUrlRejected = true,
                refreshStatus = RefreshStatus.RUNNING,
                externalM3uEnabled = true,
                externalUrlRejected = true,
            ),
        )
        compose.onNodeWithText("Adres geçersiz. https:// ile başlamalı.").assertExists()
        compose.onNodeWithText("Listeyi Şimdi Yenile").assertIsNotEnabled()
        compose.onNodeWithText("Liste yenileniyor…").assertExists()
        compose.onNodeWithText("Adres geçersiz. http:// veya https:// ile başlamalı.").assertExists()
    }

    // -------------------------------------------------------------- Remote

    /** Someone may pick "Tablet ve Telefon" on a TV box, where there is no finger to undo it. */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun touchSettings_canSwitchBackToTvWithTheRemote() {
        showSettings(SettingsUiState(uiMode = UiMode.TOUCH))
        useRemote()
        val remote = compose.onRoot()
        repeat(20) {
            if (compose.onAllNodes(hasText("TV Box") and isFocused()).fetchSemanticsNodes().isEmpty()) {
                remote.performKeyInput { pressKey(Key.DirectionDown) }
            }
        }
        compose.onNodeWithText("TV Box").assertIsFocused()
        remote.performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(listOf("mode TV"), events)
    }

    // -------------------------------------------------------------- PR-2

    @Test
    fun home_topBarCloseButtonCallsOnExit() {
        showHome(HomeUiState(false, CATEGORIES, "ulusal", channels))
        compose.onNodeWithText("Kapat").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("closeApp"), events)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun player_narrowPhoneTopOverlayCloseOpensDialogWithoutSingleTapExit() {
        showPlayer(PlaybackState.Playing(CHANNEL))
        val backBounds = compose.onNodeWithTag(PLAYER_BACK_TAG)
            .assertIsDisplayed()
            .assert(hasText("Kanallar"))
            .assertHeightIsAtLeast(48.dp)
            .getUnclippedBoundsInRoot()
        val starBounds = controls("Favorilerden çıkar").assertIsDisplayed().getUnclippedBoundsInRoot()
        val gearBounds = controls("Görüntü ve kalite").assertIsDisplayed().getUnclippedBoundsInRoot()
        val exitNode = compose.onNodeWithTag(PLAYER_EXIT_TAG)
            .assertIsDisplayed()
            .assert(hasText("Kapat"))
            .assertHeightIsAtLeast(48.dp)
        val exitBounds = exitNode.getUnclippedBoundsInRoot()
        val nameBounds = compose.onNodeWithText("Kanal 0").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("back and star do not collide", backBounds.right <= starBounds.left)
        assertTrue("gear and close do not collide", gearBounds.right <= exitBounds.left)
        assertTrue("channel text sits on its own line below controls", nameBounds.top >= backBounds.bottom)

        exitNode.performClick()
        compose.onNodeWithText("Televizyon kapatılsın mı?").assertIsDisplayed()
        assertFalse("must not single-tap exit", "closeApp" in events)

        compose.onNodeWithText("İzle").assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithText("Televizyon kapatılsın mı?").assertDoesNotExist()
        assertFalse("watch keeps playing", "closeApp" in events)

        compose.onNodeWithTag(PLAYER_EXIT_TAG).performClick()
        compose.onNodeWithText("Televizyon kapatılsın mı?").assertIsDisplayed()
        // Inside the AlertDialog, the confirm button is the last "Kapat" node.
        compose.onAllNodes(hasText("Kapat")).fetchSemanticsNodes().let { assertEquals(2, it.size) }
        compose.onAllNodes(hasText("Kapat"))[1].performClick()
        assertEquals(listOf("closeApp"), events)
    }

    @Test
    fun player_cornerClockAppearsOnlyWhenTopOverlayHidden() {
        compose.mainClock.autoAdvance = false
        showClock = true
        muted = true
        showPlayer(PlaybackState.Playing(CHANNEL))
        nextFrame()
        compose.onNodeWithTag(CLOCK_BADGE_TAG).assertDoesNotExist()
        compose.onNodeWithTag(MUTED_BADGE_TAG).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(5_000)
        nextFrame()
        val clockBounds = compose.onNodeWithTag(CLOCK_BADGE_TAG).assertIsDisplayed().getUnclippedBoundsInRoot()
        val mutedBounds = compose.onNodeWithTag(MUTED_BADGE_TAG).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("clock and muted badge do not overlap", clockBounds.right <= mutedBounds.left)
    }

    @Test
    fun player_showsCalmStatusMessagesWithoutCodes() {
        showPlayer(PlaybackState.Connecting(CHANNEL))
        compose.onNodeWithText("Kanal açılıyor, lütfen bekleyin...").assertIsDisplayed()

        playback = PlaybackState.Failed(CHANNEL, FailureReason.OFFLINE, listOf(PlaybackAction.RETRY))
        compose.onNodeWithText("İnternet bağlantısı yok").assertIsDisplayed()
        compose.onNodeWithText("Tekrar Dene").assertHeightIsAtLeast(56.dp).assertIsDisplayed()

        playback = PlaybackState.Failed(CHANNEL, FailureReason.ALL_STREAMS_FAILED, listOf(PlaybackAction.RETRY))
        compose.onNodeWithText("Bu kanal şu an açılmıyor").assertIsDisplayed()
    }

    @Test
    fun settings_largeUiAndClockTogglesReportEvents() {
        showSettings(SettingsUiState())
        compose.onNodeWithText("Büyük Görünüm").performScrollTo().performClick()
        compose.onNodeWithText("Köşe Saat").performScrollTo().performClick()
        assertEquals(listOf("largeUi true", "clock true"), events)
    }

    // ------------------------------------------------------------- Helpers

    private var playback by mutableStateOf<PlaybackState>(PlaybackState.Idle)

    private var current by mutableStateOf<ChannelUi?>(channels[0])
    private var muted by mutableStateOf(false)
    private var showClock by mutableStateOf(false)
    private var largeUi by mutableStateOf(false)
    private var playerShown by mutableStateOf(true)
    private var aspect by mutableStateOf(AspectMode.FIT)
    private var policy = QualityPolicy.TOUCH_BASIC

    /** The font size of the system. */
    private var fontScale = 1f

    private fun searchField() = compose.onNode(hasSetTextAction())

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        LocalizedContent(AppLanguage.TURKISH) {
            SadeTvTheme(ThemeMode.LIGHT, largeUi = largeUi, content = content)
        }
    }

    private fun showHome(state: HomeUiState) = show {
        HomeScreen(
            state = state,
            isDarkTheme = false,
            onSelectCategory = { events += "category $it" },
            onOpenChannel = { events += "open $it" },
            onToggleTheme = { events += "theme" },
            onOpenSettings = { events += "settings" },
            onExit = { events += "closeApp" },
        )
    }

    private fun showPlayer(initial: PlaybackState) {
        playback = initial
        val actions = object : PlayerActions {
            override fun onPrevious() { events += "previous" }
            override fun onNext() { events += "next" }
            override fun onZap(channelId: String) { events += "zap $channelId" }
            override fun onSelectQuality(quality: VideoQuality) { events += "quality $quality" }
            override fun onSelectAspectMode(mode: AspectMode) {
                events += "aspect $mode"
                aspect = mode
            }
            override fun onTogglePause() { events += "togglePause" }
            override fun onToggleMute() {
                events += "mute"
                muted = !muted
            }
            override fun onToggleFavorite(channelId: String) {
                events += "favorite $channelId"
                current = current?.let { it.copy(isFavorite = !it.isFavorite) }
            }
            override fun onShowClockOverlay(enabled: Boolean) {
                events += "clock $enabled"
                showClock = enabled
            }
            override fun onPlaybackAction(action: PlaybackAction) { events += action.name }
            override fun onExit() { events += "exit" }
        }
        show {
            val state = PlayerUiState(
                playback, current, channels, aspectMode = aspect, policy = policy,
                isMuted = muted, largeUiMode = largeUi, showClockOverlay = showClock,
            )
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                if (playerShown) PlayerScreen(state, actions, onCloseApp = { events += "closeApp" }) { }
            }
        }
    }

    private fun orientation(): Int {
        compose.waitForIdle() // A click does not wait for the effect that asks for the orientation.
        return compose.activity.requestedOrientation
    }

    private fun enlarge() {
        compose.onNodeWithText("Tam ekran").performClick()
    }

    private fun showSettings(state: SettingsUiState) = show {
        SettingsScreen(
            state,
            object : SettingsActions {
                override fun onLanguage(language: AppLanguage) { events += "language $language" }
                override fun onThemeMode(mode: ThemeMode) { events += "theme $mode" }
                override fun onUiMode(mode: UiMode) { events += "mode $mode" }
                override fun onLargeUiMode(enabled: Boolean) { events += "largeUi $enabled" }
                override fun onShowClockOverlay(enabled: Boolean) { events += "clock $enabled" }
                override fun onSaveRemoteUrl(url: String) { events += "remote $url" }
                override fun onRefresh() { events += "refresh" }
                override fun onExternalEnabled(enabled: Boolean) { events += "external $enabled" }
                override fun onSaveExternalUrl(url: String) { events += "m3u $url" }
                override fun onReset() { events += "reset" }
                override fun onExit() { events += "exit" }
            },
        )
    }

    /** How many cards share the first card's row. */
    private fun columnsOnScreen(): Int {
        val tops = channels.map { compose.onNodeWithText(it.name).getUnclippedBoundsInRoot().top }
        return tops.count { it == tops.first() }
    }

    private fun controls(description: String) = compose.onNodeWithContentDescription(description)

    private fun tapVideo() {
        compose.onNode(clickLabel("Düğmeleri göster veya gizle")).performClick()
        nextFrame()
    }

    /** With the clock stopped, state changes made by a click still have to be composed. */
    private fun nextFrame() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun clickLabel(label: String) = SemanticsMatcher("click label $label") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label == label
    }

    private fun pressBack() {
        // The real key, not the dispatcher: Compose sees it first and may use it to move the focus.
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        }
        compose.waitForIdle()
    }

    private fun keepsScreenOn() = compose.activity.window.attributes.flags and
        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0

    private companion object {
        val CHANNEL = Channel("c0", "Kanal 0", "ulusal")
        val CATEGORIES = listOf(CategoryUi("favoriler", null), CategoryUi("ulusal", "Ulusal"))
    }
}
