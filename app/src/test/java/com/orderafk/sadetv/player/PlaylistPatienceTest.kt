package com.orderafk.sadetv.player

import java.net.InetAddress
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class PlaylistPatienceTest {
    private val server = MockWebServer().apply { start() }
    private val plainClient = OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build()
    private val client = PlaylistPatience(shortTries = 2, shortTimeoutMs = 200).applyTo(plainClient)

    @After fun tearDown() = server.shutdown()

    private fun answerAfter(ms: Long) =
        server.enqueue(MockResponse().setBody("#EXTM3U").setHeadersDelay(ms, TimeUnit.MILLISECONDS))

    private fun get(path: String, client: OkHttpClient = this.client) =
        client.newCall(Request.Builder().url(server.url(path)).build()).execute().use { it.body.string() }

    @Test
    fun aServerThatIsAlwaysSlow_getsItsTimeAfterTwoShortTries() {
        repeat(3) { answerAfter(1_000) }
        repeat(2) { assertThrows(UnansweredException::class.java) { get("/a") } }
        assertEquals("#EXTM3U", get("/a"))
    }

    @Test
    fun anAnswerEndsThePatience_andAddressesAreCountedApart() {
        answerAfter(1_000)
        assertThrows(UnansweredException::class.java) { get("/a") }
        answerAfter(1_000)
        assertThrows(UnansweredException::class.java) { get("/b") }
        answerAfter(0)
        assertEquals("#EXTM3U", get("/a"))
        repeat(2) {
            answerAfter(1_000)
            assertThrows("Counts from the start again", UnansweredException::class.java) { get("/a") }
        }
    }

    @Test
    fun aServerOutOfReach_isNotTakenForASilentOne() {
        val unreachable = object : SocketFactory() {
            override fun createSocket() = object : Socket() {
                override fun connect(endpoint: SocketAddress?, timeout: Int): Unit = throw SocketTimeoutException("connect")
            }
            override fun createSocket(host: String?, port: Int) = createSocket()
            override fun createSocket(host: String?, port: Int, local: InetAddress?, localPort: Int) = createSocket()
            override fun createSocket(host: InetAddress?, port: Int) = createSocket()
            override fun createSocket(host: InetAddress?, port: Int, local: InetAddress?, localPort: Int) = createSocket()
        }
        val error = assertThrows(SocketTimeoutException::class.java) {
            get("/a", client.newBuilder().socketFactory(unreachable).build())
        }
        assertFalse(error is UnansweredException)
    }
}
