package com.orderafk.sadetv.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orderafk.sadetv.data.channels.Channel
import com.orderafk.sadetv.data.channels.ChannelConfig
import com.orderafk.sadetv.data.channels.ChannelRepository
import com.orderafk.sadetv.data.channels.ConfigSource
import com.orderafk.sadetv.data.channels.EXTERNAL_CATEGORY_ID
import com.orderafk.sadetv.data.channels.FAVORITES_CATEGORY_ID
import com.orderafk.sadetv.data.channels.activeEpgIds
import com.orderafk.sadetv.data.channels.withExternalChannels
import com.orderafk.sadetv.data.epg.EpgRepository
import com.orderafk.sadetv.data.epg.NowAndNext
import com.orderafk.sadetv.data.m3u.ExternalPlaylistRepository
import com.orderafk.sadetv.data.settings.AppLanguage
import com.orderafk.sadetv.data.settings.AspectMode
import com.orderafk.sadetv.data.settings.ThemeMode
import com.orderafk.sadetv.data.settings.UiMode
import com.orderafk.sadetv.data.settings.UserPreferences
import com.orderafk.sadetv.data.settings.UserPreferencesRepository
import com.orderafk.sadetv.data.settings.VideoQuality
import com.orderafk.sadetv.player.Connectivity
import com.orderafk.sadetv.player.FailureReason
import com.orderafk.sadetv.player.PlaybackAction
import com.orderafk.sadetv.player.PlaybackMode
import com.orderafk.sadetv.player.PlaybackState
import com.orderafk.sadetv.player.QualityPolicy
import com.orderafk.sadetv.player.SadePlayerController
import com.orderafk.sadetv.player.qualityFor
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull

/** Shared by the Touch and TV UIs. Exposes immutable state, one flow per screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val channelRepository: ChannelRepository,
    private val externalPlaylist: ExternalPlaylistRepository,
    private val epgRepository: EpgRepository,
    private val preferences: UserPreferencesRepository,
    private val controller: SadePlayerController,
    private val isTelevision: Boolean,
    /** Installed over an older version, not for the first time. */
    isUpdate: Boolean = false,
    private val connectivity: StateFlow<Connectivity> = MutableStateFlow(Connectivity.ONLINE),
    /** Known shortly after the start; until then the basic one applies. */
    private val touchPolicy: StateFlow<QualityPolicy> = MutableStateFlow(QualityPolicy.TOUCH_BASIC),
    private val clock: () -> Long = System::currentTimeMillis,
    /** Building the channel models can mean thousands of M3U entries. */
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private data class External(val status: ExternalStatus, val channels: List<Channel>)

    private data class Messages(
        val refresh: RefreshStatus = RefreshStatus.NONE,
        val remoteUrlRejected: Boolean = false,
        val externalUrlRejected: Boolean = false,
    )

    private val prefs: StateFlow<UserPreferences?> =
        preferences.preferences.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val external = MutableStateFlow(External(ExternalStatus.Off, emptyList()))
    private val externalReloads = MutableStateFlow(0)
    private val selectedCategory = MutableStateFlow(FAVORITES_CATEGORY_ID)
    private val scheduledChannel = MutableStateFlow<String?>(null)
    private val playlist = MutableStateFlow<List<Channel>>(emptyList())
    private val messages = MutableStateFlow(Messages())
    private val catchingUp = Mutex()
    private var listRefreshedAt: Long? = null

    /** Built-in channels plus the external ones in their own category. */
    private val catalog: StateFlow<ChannelConfig?> =
        combine(channelRepository.state.filterNotNull(), external) { loaded, extra ->
            loaded.config.withExternalChannels(extra.channels, EXTERNAL_CATEGORY_ID)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Null until preferences are read, so the wrong theme or UI never flashes up. */
    val app: StateFlow<AppUiState?> = flow {
        // Storage that cannot be written must not keep the screen blank.
        try { preferences.settleLanguage(isUpdate) } catch (_: IOException) { }
        emitAll(preferences.preferences)
    }
        .map {
            AppUiState(
                language = it.language ?: AppLanguage.TURKISH,
                themeMode = it.themeMode,
                mode = resolveMode(it.uiMode, isTelevision),
                autoPlayLastChannelOnTouch = it.autoPlayLastChannelOnTouch,
                lastWatchedChannelId = it.lastWatchedChannelId,
                largeUiMode = it.largeUiMode,
                showClockOverlay = it.showClockOverlay,
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The time, at once and then with every full minute. */
    private val minutes: Flow<Long> = flow {
        while (true) {
            val now = clock()
            emit(now)
            delay(MINUTE_MILLIS - Math.floorMod(now, MINUTE_MILLIS))
        }
    }

    /** Re-queried every minute while a screen is watching. */
    private val epg: Flow<Map<String, NowAndNext>> = minutes.flatMapLatest { now ->
        // A damaged database costs the program texts, never the channels.
        epgRepository.observeNowAndNext(now).catch { emit(emptyMap()) }
    }.distinctUntilChanged()

    /** Search keys are the expensive part of a model, so they follow the catalog, not the clock. */
    private val searchableCatalog: Flow<Pair<ChannelConfig, Map<String, SearchKeys>>> =
        catalog.filterNotNull().map { config ->
            config to config.channels.associate { channel ->
                val aliases = channel.aliases.map(::searchKey).filter(String::isNotEmpty)
                channel.id to SearchKeys(searchKey(channel.name), aliases)
            }
        }

    private data class SearchKeys(val name: String, val aliases: List<String>)

    private val channelModels: StateFlow<Map<String, ChannelUi>> =
        combine(
            searchableCatalog,
            prefs.filterNotNull().distinctUntilChangedBy { it.customFavorites },
            epg,
        ) { (config, searchKeys), prefs, programs ->
            val favorites = prefs.favoriteIds(config.channels)
            config.channels.associate { channel ->
                val program = channel.epgId?.trim()?.let(programs::get)
                channel.id to ChannelUi(
                    id = channel.id,
                    name = channel.name,
                    logo = channel.logo?.takeIf(String::isNotBlank),
                    now = program?.now,
                    next = program?.next,
                    isFavorite = channel.id in favorites,
                    searchKey = searchKeys.getValue(channel.id).name,
                    aliasKeys = searchKeys.getValue(channel.id).aliases,
                    nowStart = program?.nowStart,
                    nowStop = program?.nowStop,
                )
            }
        }.flowOn(computeDispatcher).whileUiActive(emptyMap())

    val home: StateFlow<HomeUiState> =
        combine(
            catalog.filterNotNull(),
            channelModels,
            selectedCategory,
            prefs.filterNotNull().map { it.favoritesOnlyMode }.distinctUntilChanged(),
        ) { config, models, selected, favoritesOnly ->
            if (models.isEmpty()) return@combine HomeUiState()
            val allModels = config.channels.mapNotNull { models[it.id] }
            val favModels = allModels.filter { it.isFavorite }
            if (favoritesOnly && favModels.isNotEmpty()) {
                return@combine HomeUiState(
                    isLoading = false,
                    categories = listOf(CategoryUi(FAVORITES_CATEGORY_ID, null)),
                    selectedCategoryId = FAVORITES_CATEGORY_ID,
                    channels = favModels,
                    allChannels = favModels,
                    favoritesOnlyMode = true,
                    favoritesOnlyEmptyFallback = false,
                )
            }
            val emptyFallback = favoritesOnly && favModels.isEmpty()
            val category = config.validCategory(selected)
            HomeUiState(
                isLoading = false,
                categories = listOf(CategoryUi(FAVORITES_CATEGORY_ID, null)) +
                    config.categories.map { CategoryUi(it.id, it.name.takeIf { _ -> it.id != EXTERNAL_CATEGORY_ID }) },
                selectedCategoryId = category,
                channels = config.channels.mapNotNull { channel ->
                    models[channel.id]?.takeIf {
                        if (category == FAVORITES_CATEGORY_ID) it.isFavorite else channel.categoryId == category
                    }
                },
                allChannels = allModels,
                favoritesOnlyMode = favoritesOnly,
                favoritesOnlyEmptyFallback = emptyFallback,
            )
        }.flowOn(computeDispatcher).whileUiActive(HomeUiState())

    /**
     * The next programs of the channel given to [showSchedule]; null while none is asked for.
     * The id travels with its programs, so they never appear under another channel's name.
     */
    val schedule: StateFlow<ScheduleUi?> =
        combine(scheduledChannel, catalog) { id, config ->
            id?.let { it to config?.channels?.find { channel -> channel.id == id }?.epgId?.trim() }
        }.distinctUntilChanged().flatMapLatest { asked ->
            val (id, epgId) = asked ?: return@flatMapLatest flowOf(null)
            if (epgId == null) return@flatMapLatest flowOf(ScheduleUi(id, emptyList()))
            minutes.flatMapLatest { now ->
                epgRepository.observeSchedule(epgId, now).catch { emit(emptyList()) }
            }.map { programs ->
                ScheduleUi(id, programs.map { ProgramUi(it.title, it.startMillis, it.stopMillis) })
            }
        }.whileUiActive(null)

    private data class Lineup(val models: Map<String, ChannelUi>, val playlist: List<ChannelUi>)

    /** Apart from [player], so that a change of the playback state does not walk through the playlist. */
    private val lineup: Flow<Lineup> =
        combine(channelModels, playlist) { models, list -> Lineup(models, list.map { models[it.id] ?: it.toUi() }) }
            .flowOn(computeDispatcher)

    val player: StateFlow<PlayerUiState> =
        combine(
            controller.state, controller.muted, lineup, prefs.filterNotNull(), touchPolicy,
        ) { state, muted, lineup, prefs, touchPolicy ->
            val mode = resolveMode(prefs.uiMode, isTelevision)
            val policy = if (mode == PlaybackMode.TV) QualityPolicy.TV else touchPolicy
            PlayerUiState(
                playback = state,
                // A channel can vanish from the catalog while it is playing.
                channel = state.channel?.let { lineup.models[it.id] ?: it.toUi() },
                playlist = lineup.playlist,
                mode = mode,
                quality = policy.offered(prefs.qualityFor(mode)),
                aspectMode = prefs.aspectMode,
                policy = policy,
                isMuted = muted,
                audioBoostEnabled = prefs.audioBoostEnabled,
                largeUiMode = prefs.largeUiMode,
                showClockOverlay = prefs.showClockOverlay,
            )
        }.whileUiActive(PlayerUiState())

    val settings: StateFlow<SettingsUiState> =
        combine(prefs.filterNotNull(), external, messages) { prefs, external, messages ->
            SettingsUiState(
                language = prefs.language ?: AppLanguage.TURKISH,
                themeMode = prefs.themeMode,
                uiMode = prefs.uiMode,
                remoteConfigUrl = prefs.remoteConfigUrl,
                remoteUrlRejected = messages.remoteUrlRejected,
                refreshStatus = messages.refresh,
                externalM3uUrl = prefs.externalM3uUrl,
                externalM3uEnabled = prefs.externalM3uEnabled,
                externalUrlRejected = messages.externalUrlRejected,
                externalStatus = external.status,
                favoritesOnlyMode = prefs.favoritesOnlyMode,
                audioBoostEnabled = prefs.audioBoostEnabled,
                largeUiMode = prefs.largeUiMode,
                showClockOverlay = prefs.showClockOverlay,
                autoPlayLastChannelOnTouch = prefs.autoPlayLastChannelOnTouch,
            )
        }.whileUiActive(SettingsUiState())

    init {
        viewModelScope.launch {
            channelRepository.loadLocal() // Instant list, then the network.
            catchUp()
        }
        // A TV box is often up before its Wi-Fi.
        viewModelScope.launch { connectivity.filter { it != Connectivity.OFFLINE }.collect { catchUp(mayWait = true) } }
        viewModelScope.launch {
            // The broadcaster may have moved; the player restarts by itself on new addresses.
            controller.state.filter { (it as? PlaybackState.Failed)?.reason == FailureReason.ALL_STREAMS_FAILED }
                .collect { catchUp(LIST_MAX_AGE_ON_FAILURE_MILLIS) }
        }
        viewModelScope.launch { keepPlayerConfigured() }
        viewModelScope.launch { keepExternalPlaylistLoaded() }
        viewModelScope.launch { keepEpgFresh() }
        viewModelScope.launch {
            // At once, even if it does not play yet: the TV reopens with exactly this channel.
            controller.state.mapNotNull { it.channel?.id }
                .distinctUntilChanged()
                .collect(preferences::setLastWatchedChannel)
        }
        viewModelScope.launch {
            catalog.filterNotNull().collect { config ->
                val byId = config.channels.associateBy { it.id }
                playlist.update { list -> list.map { byId[it.id] ?: it } }
                controller.updateChannels(config.channels)
            }
        }
        viewModelScope.launch {
            combine(
                catalog.filterNotNull(),
                prefs.filterNotNull().map { it.favoritesOnlyMode to it.customFavorites }.distinctUntilChanged(),
            ) { config, (favoritesOnly, _) ->
                if (!favoritesOnly) return@combine null
                val favorites = prefs.value?.favoriteIds(config.channels).orEmpty()
                config.channels.filter { it.id in favorites }.takeIf { it.isNotEmpty() }
            }.collect { favPlaylist ->
                if (favPlaylist != null && playlist.value.isNotEmpty()) {
                    playlist.value = favPlaylist
                    controller.updatePlaylist(favPlaylist)
                }
            }
        }
    }

    // ------------------------------------------------------------ Channels

    fun selectCategory(id: String) {
        selectedCategory.value = id
    }

    /** Opens the schedule of a channel in [schedule]; null when no panel shows one. */
    fun showSchedule(channelId: String?) {
        scheduledChannel.value = channelId
    }

    /** Plays a channel from the home screen; the visible category becomes the playlist. */
    fun play(channelId: String) {
        val config = catalog.value ?: return
        val favorites = prefs.value?.favoriteIds(config.channels).orEmpty()
        val favoritesOnly = prefs.value?.favoritesOnlyMode == true
        val (effective, emptyFallback) = effectiveChannels(config.channels, favorites, favoritesOnly)
        val channel = effective.find { it.id == channelId } ?: return
        if (favoritesOnly && !emptyFallback) {
            // Strict Favorites-Only: never fall back to config.channels even when count == 1.
            playlist.value = effective
            controller.play(channel, effective)
            return
        }
        val category = config.validCategory(selectedCategory.value)
        val visible = config.channels.filter {
            if (category == FAVORITES_CATEGORY_ID) it.id in favorites else it.categoryId == category
        }
        // Previous/next must lead somewhere, even from a single favorite.
        playlist.value = if (visible.size > 1 && channel in visible) visible else config.channels
        controller.play(channel, playlist.value)
    }

    /**
     * TV start (SPEC §4.2): plays the last watched channel, or the first
     * favorite on the first run. Does nothing if a channel is already on.
     */
    fun resumeLastChannel() {
        // After a restart of the UI the player may still have its channel, but the playlist is gone.
        fun isOn() = playlist.value.isNotEmpty() && controller.state.value.channel != null
        if (isOn()) return
        viewModelScope.launch {
            val prefs = prefs.filterNotNull().first()
            val lastId = controller.state.value.channel?.id ?: prefs.lastWatchedChannelId
            if (lastId != null) awaitChannel(lastId, prefs)
            if (isOn()) return@launch // The user was faster.

            val allChannels = catalog.filterNotNull().first().channels
            val favorites = prefs.favoriteIds(allChannels)
            val (channels, _) = effectiveChannels(allChannels, favorites, prefs.favoritesOnlyMode)
            val channel = channels.find { it.id == lastId }
                ?: channels.find { it.id in favorites }
                ?: channels.firstOrNull()
                ?: return@launch
            selectCategoryOf(channel, favorites)
            play(channel.id)
        }
    }

    /** External channels arrive later than the built-in ones; waits for them if [id] may be one. */
    private suspend fun awaitChannel(id: String, prefs: UserPreferences) {
        fun ChannelConfig.has(id: String) = channels.any { it.id == id }
        if (catalog.filterNotNull().first().has(id) || prefs.activeM3uUrl == null) return
        withTimeoutOrNull(EXTERNAL_WAIT_MILLIS) {
            val loaded = external.first { it.status is ExternalStatus.Loaded || it.status == ExternalStatus.Failed }
            if (loaded.channels.any { it.id == id }) catalog.filterNotNull().first { it.has(id) }
        }
    }

    /** Shows the tab that holds the channel on air, unless the current tab already does. */
    fun selectPlayingCategory() {
        val config = catalog.value ?: return
        val channel = config.channels.find { it.id == controller.state.value.channel?.id } ?: return
        val favorites = prefs.value?.favoriteIds(config.channels).orEmpty()
        val shown = config.validCategory(selectedCategory.value)
        val visible = if (shown == FAVORITES_CATEGORY_ID) channel.id in favorites else channel.categoryId == shown
        if (!visible) selectCategoryOf(channel, favorites)
    }

    private fun selectCategoryOf(channel: Channel, favorites: Set<String>) =
        selectCategory(if (channel.id in favorites) FAVORITES_CATEGORY_ID else channel.categoryId)

    /** Switches channel from inside the player, keeping the playlist. */
    fun zapTo(channelId: String) {
        val channel = playlist.value.find { it.id == channelId } ?: return
        controller.play(channel, playlist.value)
    }

    /**
     * Switches to the ordered favorite at 1-based [slot] (1..9).
     * Returns the chosen channel, or null if that slot is empty or out of range.
     */
    fun playFavoriteSlot(slot: Int): Channel? {
        if (slot !in 1..9) return null
        val config = catalog.value ?: return null
        val favorites = prefs.value?.favoriteIds(config.channels).orEmpty()
        val channel = config.channels.filter { it.id in favorites }.getOrNull(slot - 1) ?: return null
        play(channel.id)
        return channel
    }

    fun next() = controller.next()

    fun previous() = controller.previous()

    fun perform(action: PlaybackAction) = controller.perform(action)

    fun togglePause() = controller.togglePause()

    fun pause() = controller.pause()

    fun resume() = controller.resume()

    fun toggleMute() = controller.toggleMute()

    fun stopPlayback() = controller.stop()

    fun toggleFavorite(channelId: String) {
        val channels = catalog.value?.channels ?: return
        viewModelScope.launch { preferences.toggleFavorite(channelId, channels) }
    }

    // ------------------------------------------------------------ Settings

    fun setQuality(quality: VideoQuality) {
        viewModelScope.launch {
            when (app.value?.mode) {
                PlaybackMode.TOUCH -> preferences.setTouchQuality(quality)
                PlaybackMode.TV -> preferences.setTvQuality(quality)
                null -> Unit
            }
        }
    }

    /** How the picture fills the screen. Unlike the quality, one choice for both UIs. */
    fun setAspectMode(mode: AspectMode) {
        viewModelScope.launch { preferences.setAspectMode(mode) }
    }

    /** The next of the three, for the one button of the TV menu. */
    fun cycleAspectMode() {
        viewModelScope.launch { preferences.cycleAspectMode() }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setUiMode(mode: UiMode) {
        viewModelScope.launch { preferences.setUiMode(mode) }
    }

    fun setFavoritesOnlyMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setFavoritesOnlyMode(enabled) }
    }

    fun setAudioBoostEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAudioBoostEnabled(enabled) }
    }

    fun setLargeUiMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setLargeUiMode(enabled) }
    }

    fun setShowClockOverlay(enabled: Boolean) {
        viewModelScope.launch { preferences.setShowClockOverlay(enabled) }
    }

    fun setAutoPlayLastChannelOnTouch(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoPlayLastChannelOnTouch(enabled) }
    }

    /** "Listeyi Şimdi Yenile": channels, external playlist and (if due) the EPG. */
    fun refreshChannels() {
        if (messages.value.refresh == RefreshStatus.RUNNING) return
        messages.update { it.copy(refresh = RefreshStatus.RUNNING) }
        viewModelScope.launch {
            val updated = refreshList()
            messages.update {
                it.copy(refresh = if (updated) RefreshStatus.UPDATED else RefreshStatus.FAILED)
            }
            externalReloads.update { it + 1 }
        }
    }

    fun saveRemoteConfigUrl(url: String) {
        viewModelScope.launch {
            val accepted = preferences.setRemoteConfigUrl(url)
            messages.update { it.copy(remoteUrlRejected = !accepted, refresh = RefreshStatus.NONE) }
            if (accepted) refreshChannels()
        }
    }

    fun setExternalM3uEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setExternalM3uEnabled(enabled) }
    }

    fun saveExternalM3uUrl(url: String) {
        viewModelScope.launch {
            val accepted = preferences.setExternalM3uUrl(url)
            messages.update { it.copy(externalUrlRejected = !accepted) }
            if (accepted) externalReloads.update { it + 1 }
        }
    }

    fun resetSettings() {
        viewModelScope.launch {
            preferences.resetSettings()
            messages.value = Messages()
            refreshChannels()
        }
    }

    /** Clears feedback so it does not greet the user on the next visit. */
    fun onSettingsClosed() = messages.update {
        if (it.refresh == RefreshStatus.RUNNING) Messages(RefreshStatus.RUNNING) else Messages()
    }

    // ---------------------------------------------------------- Background

    /** The app came to the front, maybe after a night in standby, in which no timer ran. */
    fun onVisible() {
        viewModelScope.launch { catchUp() }
    }

    /**
     * Refreshes whatever is out of date. Costs nothing if everything is recent.
     *
     * Several reasons can come at once, as at the start; one run is enough for all. Only a new connection waits
     * for its turn ([mayWait]): a run that began without one can still fail.
     */
    private suspend fun catchUp(listMaxAge: Long = LIST_MAX_AGE_MILLIS, mayWait: Boolean = false) {
        if (mayWait) catchingUp.lock()
        if (mayWait || catchingUp.tryLock()) {
            try {
                // A negative age means the clock was wrong back then.
                val age = listRefreshedAt?.let { clock() - it }
                if (age == null || age !in 0 until listMaxAge) refreshList()
            } finally {
                catchingUp.unlock()
            }
        }
        catalog.value?.let { epgRepository.refreshIfNeeded(it.epgUrl, it.activeEpgIds()) }
    }

    /** Returns whether the server answered; if not, the list on disk stays. */
    private suspend fun refreshList(): Boolean {
        val updated = channelRepository.refresh().source == ConfigSource.REMOTE
        if (updated) listRefreshedAt = clock()
        return updated
    }

    private suspend fun keepPlayerConfigured() {
        combine(prefs.filterNotNull(), touchPolicy) { prefs, touchPolicy ->
            val mode = resolveMode(prefs.uiMode, isTelevision)
            val policy = if (mode == PlaybackMode.TV) QualityPolicy.TV else touchPolicy
            Pair(Triple(mode, policy.offered(prefs.qualityFor(mode)), policy), prefs.audioBoostEnabled)
        }.distinctUntilChanged().collect { (config, audioBoost) ->
            val (mode, quality, policy) = config
            controller.configure(mode, quality, policy)
            controller.setAudioBoostEnabled(audioBoost)
        }
    }

    private suspend fun keepExternalPlaylistLoaded() {
        combine(prefs.filterNotNull().map { it.activeM3uUrl }, externalReloads, ::Pair)
            .distinctUntilChanged()
            .collectLatest { (url, _) ->
                if (url == null) {
                    external.value = External(ExternalStatus.Off, emptyList())
                    return@collectLatest
                }
                external.update { it.copy(status = ExternalStatus.Loading) }
                val channels = externalPlaylist.load()
                external.value = External(
                    if (channels.isEmpty()) ExternalStatus.Failed else ExternalStatus.Loaded(channels.size),
                    channels,
                )
            }
    }

    /** The repository enforces the 12-hour throttle; asking hourly also retries failures. */
    private suspend fun keepEpgFresh() {
        catalog.filterNotNull()
            .map { it.epgUrl to it.activeEpgIds() }
            .distinctUntilChanged()
            .collectLatest { (url, ids) ->
                while (true) {
                    epgRepository.refreshIfNeeded(url, ids)
                    delay(EPG_CHECK_MILLIS)
                }
            }
    }

    // ------------------------------------------------------------- Helpers

    /** Returns effective channel list and whether favorites-only fell back due to 0 favorites. */
    private fun effectiveChannels(
        allChannels: List<Channel>,
        favorites: Set<String>,
        favoritesOnlyMode: Boolean,
    ): Pair<List<Channel>, Boolean> {
        if (!favoritesOnlyMode) return allChannels to false
        val favChannels = allChannels.filter { it.id in favorites }
        return if (favChannels.isNotEmpty()) favChannels to false else allChannels to true
    }

    /** The external category disappears when the playlist is switched off. */
    private fun ChannelConfig.validCategory(id: String): String =
        if (categories.any { it.id == id }) id else FAVORITES_CATEGORY_ID

    private fun Channel.toUi() = ChannelUi(id, name, logo, now = null, next = null, isFavorite = false)

    /** Stops the minute ticker and database queries shortly after the UI goes away. */
    private fun <T> Flow<T>.whileUiActive(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    private companion object {
        const val MINUTE_MILLIS = 60_000L
        const val EPG_CHECK_MILLIS = 60 * MINUTE_MILLIS

        /** An unchanged list costs one small request (ETag). */
        const val LIST_MAX_AGE_MILLIS = 60 * MINUTE_MILLIS
        const val LIST_MAX_AGE_ON_FAILURE_MILLIS = 10 * MINUTE_MILLIS
        const val EXTERNAL_WAIT_MILLIS = 10_000L
    }
}
