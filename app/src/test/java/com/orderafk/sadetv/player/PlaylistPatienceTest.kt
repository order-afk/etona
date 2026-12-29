package com.orderafk.sadetv.player

import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PlaylistPatienceTest {
    private val server = MockWebServer().apply { start() }
    private val client = OkHttpClient.Builder()
        .readTimeout(5, TimeUnit.SECONDS)
        .addInterceptor(PlaylistPatience(shortTimeoutMs = 200))
        .build()

    @After fun tearDown() = server.shutdown()

    private fun answerAfter(ms: Long) =
        server.enqueue(MockResponse().setBody("#EXTM3U").setHeadersDelay(ms, TimeUnit.MILLISECONDS))

    private fun get(path: String) =
        client.newCall(Request.Builder().url(server.url(path)).build()).execute().use { it.body.string() }

    @Test
    fun aServerThatIsAlwaysSlow_getsItsTimeAfterTwoShortTries() {
        repeat(3) { answerAfter(1_000) }
        repeat(2) { assertThrows(SocketTimeoutException::class.java) { get("/a") } }
        assertEquals("#EXTM3U", get("/a"))
    }

    @Test
    fun anAnswerEndsThePatience_andAddressesAreCountedApart() {
        answerAfter(1_000)
        assertThrows(SocketTimeoutException::class.java) { get("/a") }
        answerAfter(1_000)
        assertThrows(SocketTimeoutException::class.java) { get("/b") }
        answerAfter(0)
        assertEquals("#EXTM3U", get("/a"))
        repeat(2) {
            answerAfter(1_000)
            assertThrows("Counts from the start again", SocketTimeoutException::class.java) { get("/a") }
        }
    }
}
