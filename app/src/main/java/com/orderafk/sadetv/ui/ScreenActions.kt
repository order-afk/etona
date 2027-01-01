package com.orderafk.sadetv.ui

import com.orderafk.sadetv.data.settings.AppLanguage
import com.orderafk.sadetv.data.settings.AspectMode
import com.orderafk.sadetv.data.settings.ThemeMode
import com.orderafk.sadetv.data.settings.UiMode
import com.orderafk.sadetv.data.settings.VideoQuality
import com.orderafk.sadetv.player.PlaybackAction

// What the stateless screens can ask for, and the view model answering it.

internal interface PlayerActions {
    fun onPrevious()
    fun onNext()
    fun onZap(channelId: String)
    fun onSelectQuality(quality: VideoQuality)
    fun onSelectAspectMode(mode: AspectMode)
    fun onTogglePause()
    fun onToggleMute()
    fun onToggleFavorite(channelId: String)
    fun onAudioBoostEnabled(enabled: Boolean) {}
    fun onShowClockOverlay(enabled: Boolean) {}
    fun onPlaybackAction(action: PlaybackAction)
    fun onExit()
}

internal interface SettingsActions {
    fun onLanguage(language: AppLanguage)
    fun onThemeMode(mode: ThemeMode)
    fun onUiMode(mode: UiMode)
    fun onFavoritesOnlyMode(enabled: Boolean) {}
    fun onAudioBoostEnabled(enabled: Boolean) {}
    fun onLargeUiMode(enabled: Boolean) {}
    fun onShowClockOverlay(enabled: Boolean) {}
    fun onAutoPlayLastChannelOnTouch(enabled: Boolean) {}
    fun onSaveRemoteUrl(url: String)
    fun onRefresh()
    fun onExternalEnabled(enabled: Boolean)
    fun onSaveExternalUrl(url: String)
    fun onReset()
    fun onExit()
}

internal open class ViewModelPlayerActions(
    private val viewModel: MainViewModel,
    private val exit: () -> Unit,
) : PlayerActions {
    override fun onPrevious() = viewModel.previous()
    override fun onNext() = viewModel.next()
    override fun onZap(channelId: String) = viewModel.zapTo(channelId)
    override fun onSelectQuality(quality: VideoQuality) = viewModel.setQuality(quality)
    override fun onSelectAspectMode(mode: AspectMode) = viewModel.setAspectMode(mode)
    override fun onTogglePause() = viewModel.togglePause()
    override fun onToggleMute() = viewModel.toggleMute()
    override fun onToggleFavorite(channelId: String) = viewModel.toggleFavorite(channelId)
    override fun onAudioBoostEnabled(enabled: Boolean) = viewModel.setAudioBoostEnabled(enabled)
    override fun onShowClockOverlay(enabled: Boolean) = viewModel.setShowClockOverlay(enabled)
    override fun onPlaybackAction(action: PlaybackAction) = viewModel.perform(action)
    override fun onExit() = exit()
}

internal class ViewModelSettingsActions(
    private val viewModel: MainViewModel,
    private val exit: () -> Unit,
) : SettingsActions {
    override fun onLanguage(language: AppLanguage) = viewModel.setLanguage(language)
    override fun onThemeMode(mode: ThemeMode) = viewModel.setThemeMode(mode)
    override fun onUiMode(mode: UiMode) = viewModel.setUiMode(mode)
    override fun onFavoritesOnlyMode(enabled: Boolean) = viewModel.setFavoritesOnlyMode(enabled)
    override fun onAudioBoostEnabled(enabled: Boolean) = viewModel.setAudioBoostEnabled(enabled)
    override fun onLargeUiMode(enabled: Boolean) = viewModel.setLargeUiMode(enabled)
    override fun onShowClockOverlay(enabled: Boolean) = viewModel.setShowClockOverlay(enabled)
    override fun onAutoPlayLastChannelOnTouch(enabled: Boolean) = viewModel.setAutoPlayLastChannelOnTouch(enabled)
    override fun onSaveRemoteUrl(url: String) = viewModel.saveRemoteConfigUrl(url)
    override fun onRefresh() = viewModel.refreshChannels()
    override fun onExternalEnabled(enabled: Boolean) = viewModel.setExternalM3uEnabled(enabled)
    override fun onSaveExternalUrl(url: String) = viewModel.saveExternalM3uUrl(url)
    override fun onReset() = viewModel.resetSettings()
    override fun onExit() = exit()
}
