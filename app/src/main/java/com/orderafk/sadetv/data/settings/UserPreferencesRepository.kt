package com.orderafk.sadetv.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.orderafk.sadetv.data.channels.Channel
import com.orderafk.sadetv.data.channels.ChannelRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Settings, favorites and last watched channel, stored in DataStore. */
class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    /** Unknown or out-of-range stored values fall back to defaults. */
    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::toUserPreferences)
        .distinctUntilChanged()

    suspend fun setLanguage(language: AppLanguage) = set(Keys.LANGUAGE, language.name)

    /**
     * Decides once what applies until the user chooses: whoever updates keeps the Turkish UI,
     * a new installation follows the device.
     */
    suspend fun settleLanguage(isUpdate: Boolean) {
        dataStore.edit {
            if (Keys.LANGUAGE !in it) it[Keys.LANGUAGE] = (if (isUpdate) AppLanguage.TURKISH else AppLanguage.SYSTEM).name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = set(Keys.THEME_MODE, mode.name)

    suspend fun setUiMode(mode: UiMode) = set(Keys.UI_MODE, mode.name)

    suspend fun setLastWatchedChannel(channelId: String) = set(Keys.LAST_CHANNEL, channelId)

    /** Adds or removes a favorite. The first edit starts from the config's defaults. */
    suspend fun toggleFavorite(channelId: String, channels: List<Channel>) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES] ?: defaultFavoriteIds(channels)
            prefs[Keys.FAVORITES] =
                if (channelId in current) current - channelId else current + channelId
        }
    }

    /**
     * Blank restores the default URL. Returns false, storing nothing, unless
     * the URL is valid https.
     */
    suspend fun setRemoteConfigUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            dataStore.edit { it.remove(Keys.REMOTE_URL) }
            return true
        }
        if (trimmed.toHttpUrlOrNull()?.isHttps != true) return false
        set(Keys.REMOTE_URL, trimmed)
        return true
    }

    /** Accepts http or https; blank clears it. Returns false if the URL is invalid. */
    suspend fun setExternalM3uUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isNotEmpty() && trimmed.toHttpUrlOrNull() == null) return false
        set(Keys.M3U_URL, trimmed)
        return true
    }

    suspend fun setExternalM3uEnabled(enabled: Boolean) = set(Keys.M3U_ENABLED, enabled)

    suspend fun setTouchQuality(quality: VideoQuality) = set(Keys.TOUCH_QUALITY, quality.name)

    suspend fun setTvQuality(quality: VideoQuality) {
        require(quality in VideoQuality.TV_OPTIONS) { "$quality is not a TV option" }
        set(Keys.TV_QUALITY, quality.name)
    }

    suspend fun setAspectMode(mode: AspectMode) = set(Keys.ASPECT_MODE, mode.name)

    /** Steps from what is stored, so that two quick presses are two steps. */
    suspend fun cycleAspectMode() {
        dataStore.edit { it[Keys.ASPECT_MODE] = it.aspectMode().next().name }
    }

    suspend fun setFavoritesOnlyMode(enabled: Boolean) = set(Keys.FAVORITES_ONLY_MODE, enabled)

    suspend fun setAudioBoostEnabled(enabled: Boolean) = set(Keys.AUDIO_BOOST_ENABLED, enabled)

    suspend fun setLargeUiMode(enabled: Boolean) = set(Keys.LARGE_UI_MODE, enabled)

    suspend fun setShowClockOverlay(enabled: Boolean) = set(Keys.SHOW_CLOCK_OVERLAY, enabled)

    suspend fun setAutoPlayLastChannelOnTouch(enabled: Boolean) =
        set(Keys.AUTO_PLAY_LAST_CHANNEL_ON_TOUCH, enabled)

    /** Restores every setting but the language. Favorites and the last channel are personal data and stay too. */
    suspend fun resetSettings() {
        dataStore.edit { prefs ->
            val favorites = prefs[Keys.FAVORITES]
            val lastChannel = prefs[Keys.LAST_CHANNEL]
            val language = prefs[Keys.LANGUAGE]
            prefs.clear()
            language?.let { prefs[Keys.LANGUAGE] = it }
            favorites?.let { prefs[Keys.FAVORITES] = it }
            lastChannel?.let { prefs[Keys.LAST_CHANNEL] = it }
        }
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun toUserPreferences(prefs: Preferences) = UserPreferences(
        language = AppLanguage.entries.named(prefs[Keys.LANGUAGE]),
        themeMode = ThemeMode.entries.named(prefs[Keys.THEME_MODE]) ?: ThemeMode.SYSTEM,
        uiMode = UiMode.entries.named(prefs[Keys.UI_MODE]) ?: UiMode.AUTO,
        customFavorites = prefs[Keys.FAVORITES],
        lastWatchedChannelId = prefs[Keys.LAST_CHANNEL],
        remoteConfigUrl = prefs[Keys.REMOTE_URL] ?: ChannelRepository.DEFAULT_REMOTE_URL,
        externalM3uUrl = prefs[Keys.M3U_URL].orEmpty(),
        externalM3uEnabled = prefs[Keys.M3U_ENABLED] ?: false,
        touchQuality = VideoQuality.entries.named(prefs[Keys.TOUCH_QUALITY]) ?: VideoQuality.AUTO,
        tvQuality = VideoQuality.TV_OPTIONS.named(prefs[Keys.TV_QUALITY]) ?: VideoQuality.AUTO,
        aspectMode = prefs.aspectMode(),
        favoritesOnlyMode = prefs[Keys.FAVORITES_ONLY_MODE] ?: false,
        audioBoostEnabled = prefs[Keys.AUDIO_BOOST_ENABLED] ?: false,
        largeUiMode = prefs[Keys.LARGE_UI_MODE] ?: false,
        showClockOverlay = prefs[Keys.SHOW_CLOCK_OVERLAY] ?: false,
        autoPlayLastChannelOnTouch = prefs[Keys.AUTO_PLAY_LAST_CHANNEL_ON_TOUCH] ?: false,
    )

    private fun Preferences.aspectMode() = AspectMode.entries.named(this[Keys.ASPECT_MODE]) ?: AspectMode.FIT

    private fun <E : Enum<E>> List<E>.named(name: String?): E? = firstOrNull { it.name == name }

    internal object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UI_MODE = stringPreferencesKey("ui_mode")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val LAST_CHANNEL = stringPreferencesKey("last_channel")
        val REMOTE_URL = stringPreferencesKey("remote_config_url")
        val M3U_URL = stringPreferencesKey("external_m3u_url")
        val M3U_ENABLED = booleanPreferencesKey("external_m3u_enabled")
        val TOUCH_QUALITY = stringPreferencesKey("touch_quality")
        val TV_QUALITY = stringPreferencesKey("tv_quality")
        val ASPECT_MODE = stringPreferencesKey("aspect_mode")
        val FAVORITES_ONLY_MODE = booleanPreferencesKey("favorites_only_mode")
        val AUDIO_BOOST_ENABLED = booleanPreferencesKey("audio_boost_enabled")
        val LARGE_UI_MODE = booleanPreferencesKey("large_ui_mode")
        val SHOW_CLOCK_OVERLAY = booleanPreferencesKey("show_clock_overlay")
        val AUTO_PLAY_LAST_CHANNEL_ON_TOUCH = booleanPreferencesKey("auto_play_last_channel_on_touch")
    }
}
