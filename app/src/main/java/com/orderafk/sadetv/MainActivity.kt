package com.orderafk.sadetv

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.orderafk.sadetv.player.PlaybackMode
import com.orderafk.sadetv.ui.LocalizedContent
import com.orderafk.sadetv.ui.MainViewModel
import com.orderafk.sadetv.ui.isTelevision
import com.orderafk.sadetv.ui.theme.SadeTvTheme
import com.orderafk.sadetv.ui.theme.SadeTvTvTheme
import com.orderafk.sadetv.ui.theme.isDark
import com.orderafk.sadetv.ui.touch.TouchApp
import com.orderafk.sadetv.ui.tv.TvApp

/** Single activity; routes to the Touch or TV UI. */
class MainActivity : ComponentActivity() {
    private val app get() = application as SadeTvApplication

    private val viewModel: MainViewModel by viewModels {
        viewModelFactory {
            initializer {
                MainViewModel(
                    channelRepository = app.data.channels,
                    externalPlaylist = app.data.externalPlaylist,
                    epgRepository = app.data.epg,
                    preferences = app.data.userPreferences,
                    controller = app.playerController,
                    isTelevision = app.isTelevision(),
                    isUpdate = app.isUpdate(),
                    connectivity = app.network.connectivity,
                    touchPolicy = app.touchPolicy,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LifecycleStartEffect(viewModel) {
                viewModel.onVisible()
                onStopOrDispose { }
            }
            // A blank window for the few milliseconds until the settings are read.
            val state = viewModel.app.collectAsStateWithLifecycle().value ?: return@setContent
            val isDark = state.themeMode.isDark()

            // The status bar icons must follow the chosen theme, not the system's.
            LaunchedEffect(isDark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }

            val exitApp = {
                viewModel.stopPlayback()
                finishAndRemoveTask()
            }
            LocalizedContent(state.language) {
                when (state.mode) {
                    PlaybackMode.TOUCH -> SadeTvTheme(state.themeMode, largeUi = state.largeUiMode) {
                        TouchApp(viewModel, app.playerController, isDark, onExit = exitApp)
                    }
                    PlaybackMode.TV -> SadeTvTvTheme(state.themeMode, largeUi = state.largeUiMode) {
                        TvApp(viewModel, app.playerController, onExit = exitApp)
                    }
                }
            }
        }
    }
}

/** Whether an older version was here before, whose user knows the app in Turkish. */
private fun Context.isUpdate(): Boolean =
    packageManager.getPackageInfo(packageName, 0).run { firstInstallTime != lastUpdateTime }
