package com.orderafk.sadetv.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.orderafk.sadetv.R
import com.orderafk.sadetv.data.channels.EXTERNAL_CATEGORY_ID
import com.orderafk.sadetv.data.channels.FAVORITES_CATEGORY_ID
import com.orderafk.sadetv.data.settings.AppLanguage
import java.util.Locale

private val TURKISH: Locale = Locale.forLanguageTag("tr")

/** English only where it is chosen or the device speaks it; everyone else came for Turkish television. */
internal fun AppLanguage.locale(device: Locale): Locale = when (this) {
    AppLanguage.TURKISH -> TURKISH
    AppLanguage.ENGLISH -> Locale.ENGLISH
    AppLanguage.SYSTEM -> if (device.language == Locale.ENGLISH.language) Locale.ENGLISH else TURKISH
}

/**
 * Shows [content] in [language], at once and without a new activity, so playback goes on.
 *
 * A dialog has a window of its own, which starts again from the language of the device:
 * read its texts outside of it.
 */
@Composable
internal fun LocalizedContent(language: AppLanguage, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val device = LocalConfiguration.current
    // Not from the app's own configuration: for a device in German and then English, Android puts English first
    // there, as the app has no German texts.
    val locale = language.locale(Resources.getSystem().configuration.locales[0])
    val configuration = remember(device, locale) { Configuration(device).apply { setLocale(locale) } }
    val localized = remember(context, configuration) {
        LocalizedContext(context, context.createConfigurationContext(configuration).resources)
    }
    CompositionLocalProvider(LocalConfiguration provides configuration, LocalContext provides localized, content = content)
}

/** Still leads to the activity, which the player needs. */
private class LocalizedContext(base: Context, private val localized: Resources) : ContextWrapper(base) {
    override fun getResources(): Resources = localized
}

/** Whether the UI is shown in Turkish right now. */
@Composable
internal fun isTurkish(): Boolean = LocalConfiguration.current.locales[0].language == TURKISH.language

/** In Turkish the name in the channel list; in English our own for the categories we know. */
@Composable
internal fun categoryLabel(category: CategoryUi): String = when (category.id) {
    FAVORITES_CATEGORY_ID -> stringResource(R.string.category_favorites)
    EXTERNAL_CATEGORY_ID -> stringResource(R.string.category_external)
    else -> {
        val known = KNOWN_CATEGORIES[category.id].takeUnless { isTurkish() }
        known?.let { stringResource(it) } ?: category.name.orEmpty()
    }
}

private val KNOWN_CATEGORIES: Map<String, Int> = mapOf(
    "ulusal" to R.string.category_national,
    "haber" to R.string.category_news,
    "spor" to R.string.category_sports,
    "belgesel" to R.string.category_documentary,
    "cocuk" to R.string.category_children,
)
