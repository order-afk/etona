package com.orderafk.sadetv.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.hls.HlsDataSourceFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackOptions
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackSelection
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import com.orderafk.sadetv.data.channels.StreamSource
import okhttp3.OkHttpClient

/** Builds one self-contained media source per stream. */
@OptIn(UnstableApi::class)
internal class StreamSources(private val client: OkHttpClient) {

    /**
     * [hasBackup] tells whether another stream is left to try if this one fails.
     * [hasPlayed] tells whether this stream has started; it is called on loader threads.
     */
    fun create(stream: StreamSource, hasBackup: Boolean, hasPlayed: () -> Boolean): MediaSource {
        val http = stream.httpFactory(client)
        val item = MediaItem.fromUri(stream.url.trim())
        // Some hosts serve playlists as "/play?file=x.m3u8", which plain type inference misses.
        val isHls = stream.url.contains("m3u8", ignoreCase = true) ||
            Util.inferContentType(item.localConfiguration!!.uri) == C.CONTENT_TYPE_HLS
        val policy = FailFastPolicy(hasBackup, hasPlayed)
        return if (isHls) {
            // With a backup waiting, the second try gets all the time that is left for this stream.
            val patience = PlaylistPatience(shortTries = if (hasBackup) 1 else 2)
            val playlists = stream.httpFactory(patience.applyTo(client))
            val byType = HlsDataSourceFactory { type ->
                (if (type == C.DATA_TYPE_MANIFEST) playlists else http).createDataSource()
            }
            HlsMediaSource.Factory(byType).setLoadErrorHandlingPolicy(policy).createMediaSource(item)
        } else {
            ProgressiveMediaSource.Factory(http).setLoadErrorHandlingPolicy(policy).createMediaSource(item)
        }
    }

    /** A new factory per stream: headers of one stream can never reach another. */
    private fun StreamSource.httpFactory(client: OkHttpClient) = OkHttpDataSource.Factory(client).also { http ->
        userAgent?.trim()?.takeIf { it.isNotEmpty() }?.let(http::setUserAgent)
        referer?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { http.setDefaultRequestProperties(mapOf("Referer" to it)) }
    }

    /**
     * Until a stream plays, time counts: dead links fail at once, and so does
     * any playlist error if a backup is waiting. Once it plays, the buffer
     * hides short trouble, so everything is retried; the player only hears of
     * it when the buffer has run dry.
     *
     * A playlist request without an answer is no such error, see
     * [PlaylistPatience]. It is sent again, for another quality if there is one.
     */
    private class FailFastPolicy(
        private val hasBackup: Boolean,
        private val hasPlayed: () -> Boolean,
    ) : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long {
            val leave = hasBackup && loadErrorInfo.isPlaylist() && !loadErrorInfo.isUnanswered()
            val giveUp = !hasPlayed() && (loadErrorInfo.isGone() || leave)
            return if (giveUp) C.TIME_UNSET else super.getRetryDelayMsFor(loadErrorInfo)
        }

        override fun getFallbackSelectionFor(options: FallbackOptions, loadErrorInfo: LoadErrorInfo): FallbackSelection? {
            val otherQuality = loadErrorInfo.isPlaylist() && loadErrorInfo.isUnanswered()
            return if (otherQuality && options.isFallbackAvailable(LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK)) {
                FallbackSelection(LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK, SILENT_QUALITY_PAUSE_MS)
            } else {
                super.getFallbackSelectionFor(options, loadErrorInfo)
            }
        }

        /** OkHttpDataSource wraps the exception and reports a failed connection. */
        private fun LoadErrorInfo.isUnanswered() =
            generateSequence<Throwable>(exception) { it.cause }.any { it is UnansweredException }

        private fun LoadErrorInfo.isGone() =
            (exception as? InvalidResponseCodeException)?.responseCode in setOf(403, 404, 410)

        private fun LoadErrorInfo.isPlaylist() = mediaLoadData.dataType == C.DATA_TYPE_MANIFEST
    }

    private companion object {
        /** How long a quality that did not answer is left out. */
        const val SILENT_QUALITY_PAUSE_MS = 30_000L
    }
}
