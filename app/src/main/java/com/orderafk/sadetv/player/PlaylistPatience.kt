package com.orderafk.sadetv.player

import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Some servers leave single requests for a playlist without an answer, while
 * the next one is answered at once. So an address gets only [shortTimeoutMs]
 * for each of its first [shortTries]. After them the server may just be slow,
 * and the full timeout of the client applies.
 */
internal class PlaylistPatience(
    private val shortTries: Int,
    private val shortTimeoutMs: Int = SHORT_TIMEOUT_MS,
) {
    private val unanswered = ConcurrentHashMap<HttpUrl, Int>()

    fun applyTo(client: OkHttpClient): OkHttpClient =
        client.newBuilder().addInterceptor(::limitWait).addNetworkInterceptor(::nameSilence).build()

    private fun limitWait(chain: Interceptor.Chain): Response {
        val url = chain.request().url
        val tries = unanswered[url] ?: 0
        val hurried = if (tries < shortTries) {
            chain.withReadTimeout(minOf(shortTimeoutMs, chain.readTimeoutMillis()), TimeUnit.MILLISECONDS)
        } else {
            chain
        }
        try {
            return hurried.proceed(chain.request()).also { unanswered.remove(url) }
        } catch (e: UnansweredException) {
            unanswered[url] = tries + 1
            throw e
        }
    }

    /** Runs only once there is a connection, unlike a timeout that a caller sees. */
    private fun nameSilence(chain: Interceptor.Chain): Response = try {
        chain.proceed(chain.request())
    } catch (e: SocketTimeoutException) {
        throw UnansweredException(e)
    }

    private companion object {
        const val SHORT_TIMEOUT_MS = 2_500
    }
}

/** The server took the request but did not answer in time. Asking again may help. */
internal class UnansweredException(cause: Throwable) : SocketTimeoutException("No answer in time") {
    init {
        initCause(cause)
    }
}
