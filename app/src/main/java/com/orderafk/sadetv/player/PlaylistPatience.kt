package com.orderafk.sadetv.player

import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Some servers leave single requests for a playlist without an answer, while
 * the next one is answered at once. So an address gets only [shortTimeoutMs]
 * for each of its first tries. After [SHORT_TRIES] of them the server may just
 * be slow, and the full timeout of the client applies.
 */
internal class PlaylistPatience(private val shortTimeoutMs: Int = SHORT_TIMEOUT_MS) : Interceptor {
    private val unanswered = ConcurrentHashMap<HttpUrl, Int>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val url = chain.request().url
        val tries = unanswered[url] ?: 0
        val hurried = if (tries < SHORT_TRIES) {
            chain.withReadTimeout(minOf(shortTimeoutMs, chain.readTimeoutMillis()), TimeUnit.MILLISECONDS)
        } else {
            chain
        }
        try {
            return hurried.proceed(chain.request()).also { unanswered.remove(url) }
        } catch (e: SocketTimeoutException) {
            unanswered[url] = tries + 1
            throw e
        }
    }

    private companion object {
        const val SHORT_TIMEOUT_MS = 2_500
        const val SHORT_TRIES = 2
    }
}
