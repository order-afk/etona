package com.orderafk.sadetv.ui

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.orderafk.sadetv.data.settings.AppLanguage
import com.orderafk.sadetv.data.settings.AppLanguage.ENGLISH
import com.orderafk.sadetv.data.settings.AppLanguage.SYSTEM
import com.orderafk.sadetv.data.settings.AppLanguage.TURKISH
import com.orderafk.sadetv.data.settings.ThemeMode
import com.orderafk.sadetv.data.settings.UiMode
import com.orderafk.sadetv.ui.theme.SadeTvTheme
import com.orderafk.sadetv.ui.touch.HomeScreen
import com.orderafk.sadetv.ui.touch.SettingsScreen
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class LocalizationTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val rules: RuleChain = compose.onEmptyActivity()

    private var language by mutableStateOf(SYSTEM)

    @Test
    fun system_isEnglishOnlyOnAnEnglishDevice() {
        val cases = mapOf(
            (SYSTEM to "en-US") to "en", (SYSTEM to "tr-TR") to "tr", (SYSTEM to "de-DE") to "tr",
            (TURKISH to "en-GB") to "tr", (ENGLISH to "tr-TR") to "en",
        )
        for ((given, expected) in cases) {
            assertEquals("$given", expected, given.first.locale(Locale.forLanguageTag(given.second)).language)
        }
    }

    /** Android puts English first for an app that has English texts but no German ones. */
    @Test
    @Config(qualifiers = "de-rDE")
    @Suppress("DEPRECATION") // The only way to give the test device a second language.
    fun system_isTurkishOnAGermanDevice_whoseSecondLanguageIsEnglish() {
        val system = Resources.getSystem()
        val before = Configuration(system.configuration)
        val device = Configuration(before).apply { setLocales(LocaleList(Locale.GERMANY, Locale.US)) }
        system.updateConfiguration(device, system.displayMetrics)
        try {
            val context = compose.activity.createConfigurationContext(device)
            assertEquals("what the app is given", "en", context.resources.configuration.locales[0].language)
            var turkish: Boolean? = null
            compose.setContent {
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides context.resources.configuration,
                ) {
                    LocalizedContent(SYSTEM) { turkish = isTurkish() }
                }
            }
            compose.waitForIdle()
            assertEquals("Turkish", true, turkish)
        } finally {
            system.updateConfiguration(before, system.displayMetrics)
        }
    }

    @Test
    @Config(qualifiers = "tr-rTR")
    fun english_translatesKnownCategoriesAndNoNames() {
        language = ENGLISH
        showHome()
        for (text in listOf("Favorites", "News", "Müzik", "Kanal A", "Now: Akşam Haberleri")) {
            compose.onNodeWithText(text).assertExists()
        }
        language = TURKISH
        for (text in listOf("Favoriler", "Haberler", "Müzik", "Kanal A", "Şu an: Akşam Haberleri")) {
            compose.onNodeWithText(text).assertExists() // "Haberler": the name in the list, not ours.
        }
    }

    @Test
    @Config(qualifiers = "tr-rTR")
    fun dialog_followsTheChosenLanguage_onATurkishDevice() = dialogSays(ENGLISH, "Reset to Defaults", "Yes, reset", "Cancel")

    @Test
    @Config(qualifiers = "en-rUS")
    fun dialog_followsTheChosenLanguage_onAnEnglishDevice() =
        dialogSays(TURKISH, "Varsayılanlara Sıfırla", "Evet, sıfırla", "Vazgeç")

    @Test
    @Config(qualifiers = "tr-rTR")
    fun change_keepsTheContentAndTheActivity() {
        var started = 0
        var stopped = 0
        compose.setContent {
            LocalizedContent(language) {
                assertSame(compose.activity, LocalActivity.current)
                DisposableEffect(Unit) { // Stands in for the player, which must not start again.
                    started++
                    onDispose { stopped++ }
                }
            }
        }
        language = ENGLISH
        compose.waitForIdle()
        assertEquals("started, stopped", 1 to 0, started to stopped)
    }

    private fun showHome() = compose.setContent {
        LocalizedContent(language) {
            SadeTvTheme(ThemeMode.LIGHT) {
                HomeScreen(
                    state = HomeUiState(
                        isLoading = false,
                        categories = listOf(
                            CategoryUi("favoriler", null), CategoryUi("haber", "Haberler"), CategoryUi("muzik", "Müzik"),
                        ),
                        selectedCategoryId = "haber",
                        channels = listOf(ChannelUi("a", "Kanal A", null, "Akşam Haberleri", null, isFavorite = false)),
                    ),
                    isDarkTheme = false,
                    onSelectCategory = { },
                    onOpenChannel = { },
                    onToggleTheme = { },
                    onOpenSettings = { },
                )
            }
        }
    }

    private fun dialogSays(chosen: AppLanguage, open: String, vararg texts: String) {
        compose.setContent {
            LocalizedContent(chosen) {
                SadeTvTheme(ThemeMode.LIGHT) { SettingsScreen(SettingsUiState(language = chosen), NoSettingsActions) }
            }
        }
        compose.onNode(hasText(open) and hasClickAction()).performScrollTo().performClick()
        for (text in texts) compose.onNodeWithText(text).assertIsDisplayed()
    }

    private object NoSettingsActions : SettingsActions {
        override fun onLanguage(language: AppLanguage) = Unit
        override fun onThemeMode(mode: ThemeMode) = Unit
        override fun onUiMode(mode: UiMode) = Unit
        override fun onSaveRemoteUrl(url: String) = Unit
        override fun onRefresh() = Unit
        override fun onExternalEnabled(enabled: Boolean) = Unit
        override fun onSaveExternalUrl(url: String) = Unit
        override fun onReset() = Unit
        override fun onExit() = Unit
    }
}
