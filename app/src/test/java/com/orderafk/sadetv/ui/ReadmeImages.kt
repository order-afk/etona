package com.orderafk.sadetv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.view.KeyEvent
import android.view.KeyEvent.KEYCODE_DPAD_CENTER
import android.view.KeyEvent.KEYCODE_DPAD_DOWN
import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_DPAD_RIGHT
import android.view.KeyEvent.KEYCODE_DPAD_UP
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.orderafk.sadetv.R
import com.orderafk.sadetv.data.channels.Channel
import com.orderafk.sadetv.data.settings.AppLanguage
import com.orderafk.sadetv.data.settings.AspectMode
import com.orderafk.sadetv.data.settings.ThemeMode
import com.orderafk.sadetv.data.settings.VideoQuality
import com.orderafk.sadetv.player.PlaybackAction
import com.orderafk.sadetv.player.PlaybackMode
import com.orderafk.sadetv.player.PlaybackState
import com.orderafk.sadetv.player.QualityPolicy
import com.orderafk.sadetv.ui.theme.SadeTvTheme
import com.orderafk.sadetv.ui.theme.SadeTvTvTheme
import com.orderafk.sadetv.ui.touch.HomeScreen
import com.orderafk.sadetv.ui.touch.PlayerScreen
import com.orderafk.sadetv.ui.tv.TvPlayerActions
import com.orderafk.sadetv.ui.tv.TvPlayerScreen
import java.io.File
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone
import kotlin.math.roundToInt
import org.junit.After
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the pictures of README.md from the real screens, and those of README.en.md in the folder "en" beside them. The
 * channels are invented, and a drawn landscape replaces the broadcast. Skipped unless ETONA_IMAGES names the folder:
 *
 *     ETONA_IMAGES="$PWD/docs/images" ./gradlew testDebugUnitTest --tests '*ReadmeImages' --rerun
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING) // The last test puts the screens of the others together.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31])
class ReadmeImages(private val language: AppLanguage) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    private val folder: String? = System.getenv("ETONA_IMAGES")
    private val onlyOnRequest = object : ExternalResource() {
        override fun before() = assumeNotNull(folder)
    }

    @get:Rule val rules: RuleChain = RuleChain.outerRule(onlyOnRequest).around(compose.onEmptyActivity())

    private val defaultZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone(ZONE))
        compose.mainClock.autoAdvance = false
    }

    @After
    fun tearDown() = TimeZone.setDefault(defaultZone)

    @Test @Config(qualifiers = PHONE) fun home_light() = home("home-light", ThemeMode.LIGHT)
    @Test @Config(qualifiers = PHONE_NIGHT) fun home_dark() = home("home-dark", ThemeMode.DARK)
    @Test @Config(qualifiers = PHONE) fun search_light() = home("search-light", ThemeMode.LIGHT, search = "cocuk")
    @Test @Config(qualifiers = PHONE_NIGHT) fun search_dark() = home("search-dark", ThemeMode.DARK, search = "cocuk")
    @Test @Config(qualifiers = TABLET) fun tablet_light() = home("tablet-light", ThemeMode.LIGHT)
    @Test @Config(qualifiers = TABLET_NIGHT) fun tablet_dark() = home("tablet-dark", ThemeMode.DARK)

    @Test @Config(qualifiers = PHONE)
    fun player_upright() {
        player()
        keep("player")
    }

    @Test @Config(qualifiers = PHONE)
    fun player_picturePanel() {
        player()
        compose.onNodeWithContentDescription(text(R.string.picture_panel)).performClick()
        keep("picture")
    }

    /** Pressed while the window still counts as upright, as on a phone that then turns. */
    @Test @Config(qualifiers = PHONE_WIDE)
    fun player_enlarged() {
        window = object : WindowInfo {
            override val isWindowFocused = true
            override val containerSize = IntSize(1, 2)
        }
        player()
        compose.onNodeWithText(text(R.string.fullscreen)).performClick()
        window = null
        keep("fullscreen")
    }

    @Test @Config(qualifiers = TV)
    fun tv_onAir() {
        tv()
        keep("tv")
    }

    @Test @Config(qualifiers = TV)
    fun tv_schedule() {
        tv()
        press(KEYCODE_DPAD_LEFT, KEYCODE_DPAD_RIGHT)
        keep("tv-schedule")
    }

    @Test @Config(qualifiers = TV)
    fun tv_menu() {
        tv()
        press(KEYCODE_DPAD_RIGHT)
        keep("tv-menu")
    }

    @Test @Config(qualifiers = TV)
    fun tv_search() {
        tv()
        press(KEYCODE_DPAD_LEFT, KEYCODE_DPAD_LEFT, KEYCODE_DPAD_UP, KEYCODE_DPAD_CENTER)
        press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER) // B
        press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER) // E
        press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER) // L
        keep("tv-search")
    }

    // In the text colors of GitHub's light and dark pages.
    @Test @Config(qualifiers = REMOTE)
    fun remote_light() = remote("remote-light", ink = Color(0xFF1F2328), quiet = Color(0xFF59636E))

    @Test @Config(qualifiers = REMOTE)
    fun remote_dark() = remote("remote-dark", ink = Color(0xFFF0F6FC), quiet = Color(0xFF9198A1))

    /** Twice as wide as the README shows them, for sharp letters. */
    @Test
    fun zz_putTogether() {
        for (name in listOf("home-light", "home-dark", "search-light", "search-dark", "player", "picture")) {
            write(name, phone(name).shrunk(420))
        }
        write("fullscreen", phone("fullscreen").shrunk(940))
        for (name in listOf("tablet-light", "tablet-dark")) {
            write(name, framed(shots.getValue(name), bezel = 44f, corner = 64f).shrunk(700))
        }
        write("tv-schedule", tv("tv-schedule").shrunk(1680))
        for (name in listOf("tv-menu", "tv-search")) write(name, tv(name).shrunk(840))
        for (theme in listOf("light", "dark")) {
            write("showcase-$theme", showcase(theme))
            write("remote-$theme", shots.getValue("remote-$theme"))
        }
    }

    // ------------------------------------------------------------- Screens

    private fun home(name: String, theme: ThemeMode, search: String? = null) {
        show {
            SadeTvTheme(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState(false, CATEGORIES, "ulusal", CHANNELS, CHANNELS),
                        isDarkTheme = theme == ThemeMode.DARK,
                        onSelectCategory = { },
                        onOpenChannel = { },
                        onToggleTheme = { },
                        onOpenSettings = { },
                    )
                }
            }
        }
        settle()
        if (search != null) {
            compose.onNodeWithContentDescription(text(R.string.search_open)).performClick()
            settle()
            compose.onNode(hasSetTextAction()).performTextInput(search)
        }
        keep(name)
    }

    private fun player() {
        val state = PlayerUiState(
            PlaybackState.Playing(ON_AIR), CHANNELS[0], CHANNELS, PlaybackMode.TOUCH, policy = QualityPolicy.TOUCH_BASIC,
        )
        show {
            CompositionLocalProvider(LocalWindowInfo provides (window ?: LocalWindowInfo.current)) {
                SadeTvTheme(ThemeMode.DARK) { PlayerScreen(state, actions) { Broadcast() } }
            }
        }
        settle()
    }

    private fun tv() {
        useRemote()
        show {
            SadeTvTvTheme(ThemeMode.DARK) {
                TvPlayerScreen(
                    state = PlayerUiState(
                        PlaybackState.Playing(ON_AIR), CHANNELS[0], CHANNELS, PlaybackMode.TV, policy = QualityPolicy.TV,
                    ),
                    home = HomeUiState(false, CATEGORIES, "ulusal", CHANNELS.take(8), CHANNELS),
                    schedule = scheduled?.let { ScheduleUi(it, EVENING) },
                    themeMode = ThemeMode.DARK,
                    actions = actions,
                    video = { Broadcast() },
                    settings = { _, _ -> },
                    clock = { at("20:35") },
                )
            }
        }
        settle()
    }

    private fun remote(name: String, ink: Color, quiet: Color) {
        val texts = if (language == AppLanguage.ENGLISH) RemoteTexts.ENGLISH else RemoteTexts.TURKISH
        compose.activity.window.setBackgroundDrawable(ColorDrawable(0))
        show { SadeTvTheme(ThemeMode.DARK) { Remote(texts, ink, quiet) } }
        keep(name)
    }

    /** Replaces the window's own idea of its size. */
    private var window by mutableStateOf<WindowInfo?>(null)
    private var scheduled by mutableStateOf<String?>(null)

    private val actions = object : TvPlayerActions {
        override fun onShowSchedule(channelId: String?) { scheduled = channelId }
        override fun onPrevious() = Unit
        override fun onNext() = Unit
        override fun onZap(channelId: String) = Unit
        override fun onSelectQuality(quality: VideoQuality) = Unit
        override fun onSelectAspectMode(mode: AspectMode) = Unit
        override fun onTogglePause() = Unit
        override fun onToggleMute() = Unit
        override fun onToggleFavorite(channelId: String) = Unit
        override fun onPlaybackAction(action: PlaybackAction) = Unit
        override fun onExit() = Unit
        override fun onSelectCategory(categoryId: String) = Unit
        override fun onCycleAspectMode() = Unit
        override fun onPause() = Unit
        override fun onResume() = Unit
        override fun onOpenDrawer() = Unit
        override fun onThemeMode(mode: ThemeMode) = Unit
    }

    // ------------------------------------------------------------- Helpers

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        LocalizedContent(language) {
            localized = LocalContext.current
            content()
        }
    }

    /** Of the screens in their language. */
    private lateinit var localized: Context
    private fun text(id: Int): String = localized.getString(id)

    private fun press(vararg codes: Int) {
        for (code in codes) {
            compose.runOnUiThread {
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
            settle()
        }
    }

    /** Long enough for every fade, short enough for the controls to stay. */
    private fun settle() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
    }

    private fun keep(name: String) {
        settle()
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            shots[name] = createBitmap(view.width, view.height).also { view.draw(Canvas(it)) }
        }
    }

    private fun write(name: String, picture: Bitmap) {
        val file = File(checkNotNull(folder), if (language == AppLanguage.ENGLISH) "en/$name.png" else "$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The screen in a plain dark device. The light rim keeps it visible on a dark page. */
    private fun framed(screen: Bitmap, bezel: Float, corner: Float): Bitmap {
        val rim = 3f
        val edge = bezel + rim
        val result = createBitmap(screen.width + (2 * edge).toInt(), screen.height + (2 * edge).toInt())
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val outer = RectF(0f, 0f, result.width.toFloat(), result.height.toFloat())
        canvas.drawRoundRect(outer, corner, corner, paint.apply { color = 0xFF5B6270.toInt() })
        outer.inset(rim, rim)
        canvas.drawRoundRect(outer, corner - rim, corner - rim, paint.apply { color = 0xFF14161B.toInt() })
        outer.inset(bezel, bezel)
        val inner = (corner - edge).coerceAtLeast(6f)
        // A shader instead of a clip, for smooth corners.
        paint.shader = BitmapShader(screen, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setTranslate(edge, edge) })
        }
        canvas.drawRoundRect(outer, inner, inner, paint)
        return result
    }

    private fun phone(name: String) = framed(shots.getValue(name), bezel = 18f, corner = 74f)
    private fun tv(name: String) = framed(shots.getValue(name), bezel = 18f, corner = 26f)

    /** Halved step by step, because one large step would leave jagged letters. */
    private fun Bitmap.shrunk(width: Int): Bitmap {
        var result = this
        while (result.width >= 2 * width) result = result.scale(result.width / 2, result.height / 2)
        return result.scale(width, (width.toFloat() * height / this.width).roundToInt())
    }

    /** The two interfaces side by side: the TV on air and the channels on a phone. */
    private fun showcase(theme: String): Bitmap {
        val set = tv("tv").shrunk(1390)
        val phone = phone("home-$theme").shrunk(350)
        val result = createBitmap(1720, 900)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val floor = 868f
        for (x in listOf(330f, 970f)) { // Feet, half hidden by the set.
            paint.color = 0xFF5B6270.toInt()
            canvas.drawRoundRect(RectF(x, 760f, x + 90f, floor), 8f, 8f, paint)
            paint.color = 0xFFFFD54F.toInt()
            canvas.drawRoundRect(RectF(x - 15f, floor - 8f, x + 105f, floor + 8f), 8f, 8f, paint)
        }
        canvas.drawBitmap(set, 0f, 20f, null)
        canvas.drawBitmap(phone, result.width - phone.width.toFloat(), floor + 8f - phone.height, null)
        return result
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun languages() = listOf(AppLanguage.TURKISH, AppLanguage.ENGLISH)

        /** The screens of the tests so far. */
        private val shots = mutableMapOf<String, Bitmap>()

        private const val PHONE = "tr-rTR-w393dp-h851dp-port-xhdpi"
        private const val PHONE_NIGHT = "tr-rTR-w393dp-h851dp-port-night-xhdpi"
        private const val PHONE_WIDE = "tr-rTR-w851dp-h393dp-land-xhdpi"
        private const val TABLET = "tr-rTR-w960dp-h600dp-land-xhdpi"
        private const val TABLET_NIGHT = "tr-rTR-w960dp-h600dp-land-night-xhdpi"
        private const val TV = "tr-rTR-w960dp-h540dp-land-television-xhdpi"
        private const val REMOTE = "tr-rTR-w840dp-h330dp-land-xhdpi"
        private val ZONE: ZoneId = ZoneId.of("Europe/Istanbul")

        private fun at(time: String): Long =
            ZonedDateTime.of(2026, 12, 27, 0, 0, 0, 0, ZONE).with(LocalTime.parse(time)).toInstant().toEpochMilli()

        private val CATEGORIES = listOf(
            CategoryUi("favoriler", null), CategoryUi("ulusal", "Ulusal"), CategoryUi("haber", "Haber"),
            CategoryUi("spor", "Spor"), CategoryUi("belgesel", "Belgesel & Yaşam"), CategoryUi("cocuk", "Çocuk"),
        )

        /** Invented: names and logos of real channels belong to their owners. */
        private val CHANNELS = listOf(
            channel("Yakamoz TV", "Sahil Yolu", "Gece Haberleri", favorite = true, "20:00", "21:15"),
            channel("Çınar TV", "Ev Yemekleri", "Bahçe Günlüğü"),
            channel("Martı TV", "Film Kuşağı", "Hava Durumu", favorite = true),
            channel("Lodos TV", "Komşu Sohbeti", "Akşam Müziği"),
            channel("Poyraz Haber", "Gün Sonu", "Ekonomi Notları"),
            channel("Zirve Spor", "Haftanın Maçı", "Spor Gündemi", favorite = true),
            channel("Pusula Belgesel", "Derin Deniz", "Göçmen Kuşlar"),
            channel("Uçurtma Çocuk", "Masal Saati", "Boyama Kulübü"),
            channel("Kaşif Belgesel", "Dağ Yolları", "Eski Meslekler"),
            channel("Topaç Çocuk", "Sayılar", "İyi Geceler"),
            channel("Defne TV", "Şarkı Defteri", "Gece Müziği"),
            channel("Papatya TV", "El Emeği", "Çay Molası"),
        )

        private val ON_AIR = Channel("Yakamoz TV", "Yakamoz TV", "ulusal")

        private val EVENING = listOf(
            ProgramUi("Sahil Yolu", at("20:00"), at("21:15")),
            ProgramUi("Gece Haberleri", at("21:15"), at("22:00")),
            ProgramUi("Film Kuşağı", at("22:00"), at("23:50")),
            ProgramUi("Gece Müziği", at("23:50"), at("23:59")),
        )

        private fun channel(
            name: String, now: String, next: String, favorite: Boolean = false, start: String? = null, stop: String? = null,
        ) = ChannelUi(name, name, null, now, next, favorite, nowStart = start?.let(::at), nowStop = stop?.let(::at))
    }
}

/** What each key does, and the name of the key. */
private enum class RemoteTexts(
    val up: Pair<String, String>,
    val right: Pair<String, String>,
    val down: Pair<String, String>,
    val left: Pair<String, String>,
    val back: Pair<String, String>,
    val backKey: String,
) {
    TURKISH(
        up = "Sonraki kanal" to "Yukarı ok",
        right = "Menü" to "Sağ ok",
        down = "Önceki kanal" to "Aşağı ok",
        left = "Kanal listesi ve arama" to "OK veya sol ok",
        back = "Çıkış" to "Geri tuşuna iki kez",
        backKey = "Geri",
    ),
    ENGLISH(
        up = "Next channel" to "Up arrow",
        right = "Menu" to "Right arrow",
        down = "Previous channel" to "Down arrow",
        left = "Channel list and search" to "OK or left arrow",
        back = "Exit" to "Back key twice",
        backKey = "Back",
    ),
}

/** The arrow keys of a remote and what each does while nothing is open. */
@Composable
private fun Remote(texts: RemoteTexts, ink: Color, quiet: Color) {
    val measurer = rememberTextMeasurer()
    val bold = MaterialTheme.typography.titleLarge.copy(color = ink, fontWeight = FontWeight.Bold)
    val plain = MaterialTheme.typography.bodyMedium.copy(color = quiet)
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, 138.dp.toPx())
        val outer = 118.dp.toPx()
        val inner = 46.dp.toPx()
        val yellow = Color(0xFFFFD54F)

        drawCircle(Color(0xFF5B6270), outer + 1.5.dp.toPx(), center)
        drawCircle(Color(0xFF14161B), outer, center)
        drawCircle(Color(0xFF0B3D91), inner, center)
        val ok = measurer.measure("OK", bold.copy(color = Color.White))
        drawText(ok, topLeft = center - Offset(ok.size.width / 2f, ok.size.height / 2f))
        val reach = (outer + inner) / 2
        for ((dx, dy) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) {
            val tip = center + Offset(dx, dy) * (reach + 9.dp.toPx())
            val back = center + Offset(dx, dy) * (reach - 7.dp.toPx())
            val side = Offset(-dy, dx) * 13.dp.toPx()
            drawPath(
                Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(back.x + side.x, back.y + side.y)
                    lineTo(back.x - side.x, back.y - side.y)
                    close()
                },
                yellow,
            )
        }
        val key = Offset(center.x, 298.dp.toPx())
        fun pill(color: Color, halfWidth: Float, halfHeight: Float) = drawRoundRect(
            color,
            key - Offset(halfWidth.dp.toPx(), halfHeight.dp.toPx()),
            Size(2 * halfWidth.dp.toPx(), 2 * halfHeight.dp.toPx()),
            CornerRadius(halfHeight.dp.toPx()),
        )
        pill(Color(0xFF5B6270), 51.5f, 23.5f)
        pill(Color(0xFF14161B), 50f, 22f)
        val backText = measurer.measure(texts.backKey, bold.copy(color = Color.White, fontSize = bold.fontSize * 0.9f))
        drawText(backText, topLeft = key - Offset(backText.size.width / 2f, backText.size.height / 2f))

        /** A line from [keyEdge] to the text beside it: what happens, and below it the key. */
        fun note(keyEdge: Offset, right: Boolean, text: Pair<String, String>) {
            val sign = if (right) 1 else -1
            val end = center.x + sign * 160.dp.toPx()
            drawLine(quiet, keyEdge, Offset(end, keyEdge.y), 1.5.dp.toPx())
            drawCircle(quiet, 3.dp.toPx(), keyEdge)
            val head = measurer.measure(text.first, bold)
            val sub = measurer.measure(text.second, plain)
            val top = keyEdge.y - (head.size.height + sub.size.height) / 2f
            fun x(width: Int) = if (right) end + 12.dp.toPx() else end - 12.dp.toPx() - width
            drawText(head, topLeft = Offset(x(head.size.width), top))
            drawText(sub, topLeft = Offset(x(sub.size.width), top + head.size.height))
        }

        fun beside(dx: Float, dy: Float) = center + Offset(dx.dp.toPx(), dy.dp.toPx())
        note(beside(26f, -81f), right = true, texts.up)
        note(beside(103f, 0f), right = true, texts.right)
        note(beside(26f, 81f), right = true, texts.down)
        note(beside(-103f, 0f), right = false, texts.left)
        note(key - Offset(40.dp.toPx(), 0f), right = false, texts.back)
    }
}

/** Stands in for the video: a 16:9 evening by the sea, as large as the window allows. */
@Composable
private fun Broadcast() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Canvas(Modifier.aspectRatio(16f / 9f)) { eveningByTheSea() }
}

private fun DrawScope.eveningByTheSea() {
    val w = size.width
    val h = size.height
    val horizon = 0.60f * h
    val sun = Offset(0.60f * w, 0.50f * h)

    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFF0B2F73), 0.45f to Color(0xFF3D6FB8), 0.78f to Color(0xFFF2A65A), 1f to Color(0xFFFFD98A),
            endY = horizon,
        ),
        size = Size(w, horizon),
    )
    drawCircle(
        Brush.radialGradient(listOf(Color(0x99FFE9A8), Color(0x00FFE9A8)), sun, 0.34f * h), 0.34f * h, sun,
    )
    drawCircle(Color(0xFFFFF0C2), 0.075f * h, sun)

    // From far to near: each range darker than the one behind it.
    ridge(Color(0xFF8A8FB8), horizon, 0.47f, 0.42f, 0.50f, 0.46f, 0.52f, 0.49f, 0.44f, 0.48f)
    ridge(Color(0xFF4F639C), horizon, 0.52f, 0.49f, 0.53f, 0.56f, 0.585f, 0.57f, 0.52f, 0.46f)

    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFFF0B070), Color(0xFF4A78B5), Color(0xFF0D3476)), startY = horizon, endY = h,
        ),
        Offset(0f, horizon), Size(w, h - horizon),
    )
    // The sun on the water, wider and more broken towards the viewer.
    for (i in 0 until 11) {
        val y = horizon + (0.012f + 0.0031f * i * i) * h
        val half = (0.020f + 0.0065f * i) * w
        val shift = (if (i % 2 == 0) 0.004f else -0.005f) * w * (1 + i / 4)
        drawLine(
            Color(0xFFFFE9B0).copy(alpha = 0.85f - 0.06f * i),
            Offset(sun.x - half + shift, y), Offset(sun.x + half + shift, y),
            strokeWidth = (0.004f + 0.0006f * i) * h, cap = StrokeCap.Round,
        )
    }

    sailboat(Offset(0.36f * w, 0.70f * h), 0.17f * h)
    sailboat(Offset(0.77f * w, 0.625f * h), 0.06f * h)

    // The headland with a lighthouse, nearest to the viewer.
    val land = Path().apply {
        moveTo(w, 0.60f * h)
        cubicTo(0.95f * w, 0.60f * h, 0.92f * w, 0.70f * h, 0.86f * w, 0.74f * h)
        cubicTo(0.80f * w, 0.80f * h, 0.78f * w, 0.90f * h, 0.70f * w, h)
        lineTo(w, h)
        close()
    }
    drawPath(land, Color(0xFF0A2350))
    val x = 0.935f * w
    val tower = Path().apply {
        moveTo(x - 0.012f * w, 0.67f * h); lineTo(x - 0.008f * w, 0.40f * h)
        lineTo(x + 0.008f * w, 0.40f * h); lineTo(x + 0.012f * w, 0.67f * h); close()
    }
    drawPath(tower, Color(0xFFF4F6FB))
    drawRect(Color(0xFFB9413A), Offset(x - 0.0098f * w, 0.49f * h), Size(0.0196f * w, 0.055f * h))
    drawRect(Color(0xFF0A2350), Offset(x - 0.012f * w, 0.392f * h), Size(0.024f * w, 0.012f * h))
    drawRect(Color(0xFFFFD54F), Offset(x - 0.006f * w, 0.350f * h), Size(0.012f * w, 0.042f * h))
    val roof = Path().apply {
        moveTo(x - 0.010f * w, 0.350f * h); lineTo(x, 0.318f * h); lineTo(x + 0.010f * w, 0.350f * h); close()
    }
    drawPath(roof, Color(0xFFB9413A))

    for ((bx, by, s) in listOf(Triple(0.22f, 0.24f, 1f), Triple(0.27f, 0.20f, 0.75f), Triple(0.31f, 0.265f, 0.6f))) {
        gull(Offset(bx * w, by * h), 0.022f * w * s)
    }
}

private fun DrawScope.ridge(color: Color, base: Float, vararg heights: Float) {
    val step = size.width / (heights.size - 1)
    val path = Path().apply {
        moveTo(0f, base)
        lineTo(0f, heights[0] * size.height)
        for (i in 1 until heights.size) {
            val from = heights[i - 1] * size.height
            val to = heights[i] * size.height
            cubicTo((i - 0.5f) * step, from, (i - 0.5f) * step, to, i * step, to)
        }
        lineTo(size.width, base)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.sailboat(at: Offset, height: Float) {
    fun shape(vararg points: Float) = Path().apply {
        moveTo(at.x + points[0] * height, at.y + points[1] * height)
        for (i in 2 until points.size step 2) lineTo(at.x + points[i] * height, at.y + points[i + 1] * height)
        close()
    }
    drawPath(shape(0.03f, -1f, 0.03f, -0.14f, 0.46f, -0.14f), Color.White)
    drawPath(shape(-0.03f, -0.86f, -0.03f, -0.14f, -0.36f, -0.14f), Color(0xFFFFD54F))
    drawPath(shape(-0.48f, -0.08f, 0.54f, -0.08f, 0.38f, 0.08f, -0.36f, 0.08f), Color(0xFF0A2350))
}

private fun DrawScope.gull(at: Offset, wing: Float) {
    val path = Path().apply {
        moveTo(at.x - wing, at.y)
        quadraticTo(at.x - wing / 2, at.y - wing * 0.55f, at.x, at.y)
        quadraticTo(at.x + wing / 2, at.y - wing * 0.55f, at.x + wing, at.y)
    }
    drawPath(path, Color(0xE6FFFFFF), style = Stroke(wing * 0.13f, cap = StrokeCap.Round))
}
