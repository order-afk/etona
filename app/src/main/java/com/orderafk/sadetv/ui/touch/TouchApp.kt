package com.orderafk.sadetv.ui.touch

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orderafk.sadetv.data.settings.ThemeMode
import com.orderafk.sadetv.player.PlayerHost
import com.orderafk.sadetv.player.SadePlayerController
import com.orderafk.sadetv.ui.MainViewModel
import com.orderafk.sadetv.ui.ViewModelPlayerActions
import com.orderafk.sadetv.ui.ViewModelSettingsActions
import com.orderafk.sadetv.ui.theme.SadeTvTheme

private enum class Screen { HOME, PLAYER, SETTINGS }

/** Phone and tablet UI: channel grid, fullscreen player and settings. */
@Composable
fun TouchApp(
    viewModel: MainViewModel,
    controller: SadePlayerController,
    isDarkTheme: Boolean,
    onExit: () -> Unit = {},
) {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var autoPlayConsumed by rememberSaveable { mutableStateOf(false) }
    val appState by viewModel.app.collectAsStateWithLifecycle()
    val homeState by viewModel.home.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (screen == Screen.PLAYER && controller.state.value.channel == null) {
            // Restored after process death: nothing is playing any more.
            screen = Screen.HOME
        }
    }

    LaunchedEffect(appState, homeState.isLoading) {
        if (autoPlayConsumed) return@LaunchedEffect
        if (screen == Screen.PLAYER) {
            autoPlayConsumed = true
            return@LaunchedEffect
        }
        val app = appState ?: return@LaunchedEffect
        if (homeState.isLoading) return@LaunchedEffect
        autoPlayConsumed = true
        val lastId = app.lastWatchedChannelId
        val hasValidLast = lastId != null && homeState.allChannels.any { it.id == lastId }
        if (screen == Screen.HOME && app.autoPlayLastChannelOnTouch && hasValidLast) {
            screen = Screen.PLAYER
            viewModel.resumeLastChannel()
        } else {
            // Coming from the TV UI, where a channel is always on.
            viewModel.stopPlayback()
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (screen) {
            Screen.HOME -> {
                val state by viewModel.home.collectAsStateWithLifecycle()
                ReportDrawnWhen { !state.isLoading }
                HomeScreen(
                    state = state,
                    isDarkTheme = isDarkTheme,
                    onSelectCategory = viewModel::selectCategory,
                    onOpenChannel = { id ->
                        viewModel.play(id)
                        screen = Screen.PLAYER
                    },
                    onToggleTheme = {
                        viewModel.setThemeMode(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                    },
                    onOpenSettings = { screen = Screen.SETTINGS },
                    onExit = onExit,
                )
            }

            Screen.PLAYER -> {
                val state by viewModel.player.collectAsStateWithLifecycle()
                val actions = remember(viewModel) {
                    ViewModelPlayerActions(viewModel) {
                        viewModel.stopPlayback()
                        screen = Screen.HOME
                    }
                }
                // Always dark: bright panels next to a moving picture are tiring.
                SadeTvTheme(ThemeMode.DARK, largeUi = appState?.largeUiMode == true) {
                    PlayerScreen(state, actions, onCloseApp = onExit) {
                        PlayerHost(controller, Modifier.fillMaxSize(), state.aspectMode)
                    }
                }
            }

            Screen.SETTINGS -> {
                val state by viewModel.settings.collectAsStateWithLifecycle()
                val actions = remember(viewModel) {
                    ViewModelSettingsActions(viewModel) {
                        viewModel.onSettingsClosed()
                        screen = Screen.HOME
                    }
                }
                SettingsScreen(state, actions)
            }
        }
    }
}
