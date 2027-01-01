package com.orderafk.sadetv.ui.touch

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import com.orderafk.sadetv.data.channels.ChannelRepository
import com.orderafk.sadetv.data.epg.EpgDatabase
import com.orderafk.sadetv.data.epg.EpgRepository
import com.orderafk.sadetv.data.m3u.ExternalPlaylistRepository
import com.orderafk.sadetv.data.settings.UserPreferencesRepository
import com.orderafk.sadetv.player.Connectivity
import com.orderafk.sadetv.player.HlsTestServer
import com.orderafk.sadetv.player.PlaybackState
import com.orderafk.sadetv.player.QualityPolicy
import com.orderafk.sadetv.player.SadePlayerController
import com.orderafk.sadetv.player.TestRenderers
import com.orderafk.sadetv.player.VideoDecoderRule
import com.orderafk.sadetv.ui.LocalizedContent
import com.orderafk.sadetv.ui.MainViewModel
import com.orderafk.sadetv.ui.onEmptyActivity
import com.orderafk.sadetv.ui.theme.SadeTvTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
class TouchAppAutoPlayTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    private val folder = TemporaryFolder()
    private val videoDecoder = VideoDecoderRule()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(folder).around(videoDecoder).around(compose.onEmptyActivity())

    private val app = RuntimeEnvironment.getApplication()
    private val server = HlsTestServer()
    private val configServer = MockWebServer()
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val storeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val viewModels = ViewModelStore()

    private lateinit var client: OkHttpClient
    private lateinit var database: EpgDatabase
    private lateinit var preferences: UserPreferencesRepository
    private lateinit var controller: SadePlayerController
    private lateinit var model: MainViewModel

    @Before
    fun setUp() {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        configServer.useHttps(
            HandshakeCertificates.Builder().heldCertificate(certificate).build().sslSocketFactory(), false,
        )
        configServer.start()
        val trust = HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()
        client = OkHttpClient.Builder().sslSocketFactory(trust.sslSocketFactory(), trust.trustManager).build()

        database = Room.inMemoryDatabaseBuilder(app, EpgDatabase::class.java).build()
        val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = storeScope) {
            File(folder.root, "settings.preferences_pb")
        }
        preferences = UserPreferencesRepository(store)
        controller = SadePlayerController(
            app, { client }, MutableStateFlow(Connectivity.ONLINE), MutableStateFlow(false), scope, TestRenderers(app),
        )
    }

    @After
    fun tearDown() {
        viewModels.clear()
        controller.release()
        scope.cancel()
        storeScope.cancel()
        database.close()
        server.close()
        configServer.close()
    }

    @Test
    fun autoPlayLastChannel_opensPlayerOnceOnColdLaunch_andBackStopsWithoutLoop() {
        val streamUrl = server.audio("last")
        val configBody = """
            {
              "version": 1,
              "updatedAt": "2026-01-01T00:00:00Z",
              "categories": [{"id": "ulusal", "name": "Ulusal", "order": 1}],
              "channels": [
                {"id": "a", "name": "Kanal A", "categoryId": "ulusal", "isDefaultFavorite": true, "streams": [{"url": "$streamUrl"}]},
                {"id": "b", "name": "Kanal B", "categoryId": "ulusal", "isDefaultFavorite": false, "streams": [{"url": "$streamUrl"}]}
              ]
            }
        """.trimIndent()
        configServer.enqueue(MockResponse().setBody(configBody))
        val remoteUrl = configServer.url("/channels.json").toString()

        runBlocking {
            preferences.setRemoteConfigUrl(remoteUrl)
            preferences.setAutoPlayLastChannelOnTouch(true)
            preferences.setLastWatchedChannel("b")
        }

        val channels = ChannelRepository(
            httpClient = { client },
            directory = File(folder.root, "channels"),
            remoteUrl = { remoteUrl },
            openBundled = { configBody.byteInputStream() },
        )
        val external = ExternalPlaylistRepository(
            httpClient = { client },
            directory = File(folder.root, "ext"),
            activeUrl = { null },
        )
        val epg = EpgRepository({ client }, database, folder.newFolder())
        model = MainViewModel(
            channelRepository = channels,
            externalPlaylist = external,
            epgRepository = epg,
            preferences = preferences,
            controller = controller,
            isTelevision = false,
            touchPolicy = MutableStateFlow(QualityPolicy.TOUCH_BASIC),
        )
        viewModels.put("main", model)

        compose.setContent {
            val state = model.app.collectAsStateWithLifecycle().value ?: return@setContent
            LocalizedContent(state.language) {
                SadeTvTheme(state.themeMode) {
                    TouchApp(model, controller, isDarkTheme = false)
                }
            }
        }

        compose.waitUntil(timeoutMillis = 15_000) {
            controller.state.value.channel?.id == "b"
        }
        compose.onNodeWithText("Kanal B").assertIsDisplayed()

        // Press Back -> returns to Home and stops playback without re-triggering auto-play
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(timeoutMillis = 10_000) {
            controller.state.value == PlaybackState.Idle
        }
        compose.onNodeWithText("Etona").assertIsDisplayed()
        assertTrue(controller.state.value == PlaybackState.Idle)
    }
}
