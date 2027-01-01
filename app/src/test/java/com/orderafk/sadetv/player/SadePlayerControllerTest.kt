package com.orderafk.sadetv.player

import android.media.AudioManager
import android.os.SystemClock
import com.orderafk.sadetv.data.channels.Channel
import com.orderafk.sadetv.data.channels.StreamSource
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Sources, failures, network and lifecycle. See [PlayerQualityTest] for what is selected. */
class SadePlayerControllerTest : PlayerTestCase() {
    // ------------------------------------------------------------ Fallback

    @Test
    fun workingStream_playsWithoutRetryMessage() {
        val channel = channel(server.audio("ok"))
        controller.play(channel)
        awaitPlaying()
        assertEquals(
            listOf(PlaybackState.Idle, PlaybackState.Connecting(channel), PlaybackState.Playing(channel)),
            states,
        )
        pump(5_000)
        assertTrue("really progresses", controller.player.value!!.currentPosition in 4_500..5_500)
    }

    @Test
    fun deadLinks_advanceSilentlyInOrderWithoutRepeats() {
        val channel = channel(
            server.status("/a.m3u8", 403),
            server.status("/b.m3u8", 404),
            server.status("/c.m3u8", 410),
            server.text("/d.m3u8", "<html>not a playlist</html>"),
            server.audio("ok"),
        )
        val startedAt = SystemClock.elapsedRealtime()
        controller.play(channel)
        awaitPlaying()

        assertEquals(
            listOf("/a.m3u8", "/b.m3u8", "/c.m3u8", "/d.m3u8", "/ok.m3u8"),
            server.paths().filter { it.endsWith(".m3u8") },
        )
        assertTrue("Dead links must not wait for the timeout", elapsedSince(startedAt) < 8_000)
        assertEquals(
            listOf(
                PlaybackState.Idle,
                PlaybackState.Connecting(channel),
                PlaybackState.Retrying(channel),
                PlaybackState.Playing(channel),
            ),
            states,
        )
    }

    @Test
    fun allStreamsFailed_offersRetryAndNextChannel() {
        val broken = channel(server.status("/a.m3u8", 404), server.status("/b.m3u8", 403), id = "broken")
        val good = channel(server.audio("ok"), id = "good")
        controller.play(broken, listOf(broken, good))
        val failed = awaitFailed()
        assertEquals(FailureReason.ALL_STREAMS_FAILED, failed.reason)
        assertEquals(listOf(PlaybackAction.RETRY, PlaybackAction.NEXT_CHANNEL), failed.actions)

        server.audio("a") // The first source comes back.
        controller.perform(PlaybackAction.RETRY)
        awaitPlaying()
        assertEquals("broken", controller.state.value.channel?.id)

        controller.perform(PlaybackAction.NEXT_CHANNEL)
        awaitPlaying()
        assertEquals("good", controller.state.value.channel?.id)
    }

    @Test
    fun emptyOrPlaceholderStreams_failWithoutTouchingThePlayer() {
        for (channel in listOf(channel(), channel("", "  "))) {
            controller.play(channel, listOf(channel))
            val failed = controller.state.value as PlaybackState.Failed
            assertEquals(FailureReason.ALL_STREAMS_FAILED, failed.reason)
            assertEquals("No other channel to offer", listOf(PlaybackAction.RETRY), failed.actions)
            controller.retry()
            assertTrue(controller.state.value is PlaybackState.Failed)
        }
        assertNull(controller.player.value)
        controller.play(channel(), emptyList())
        controller.next() // An empty channel list must not crash either.
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun invalidUrlOrHeader_fallsBackInsteadOfCrashing() {
        val streams = listOf(
            StreamSource("not a url"),
            StreamSource("ftp://host/x.m3u8"),
            StreamSource(server.url("/x.m3u8"), userAgent = "Kötü\nBaşlık"),
            StreamSource(server.audio("ok")),
        )
        controller.play(Channel("x", "X", "c", streams = streams))
        awaitPlaying()
    }

    @Test
    fun serverErrorOnThePlaylist_switchesAtOnceIfThereIsABackup() {
        val startedAt = SystemClock.elapsedRealtime()
        controller.play(channel(server.status("/a.m3u8", 502), server.audio("ok")))
        awaitPlaying(stepMs = 1)
        assertTrue("after ${elapsedSince(startedAt)} ms", elapsedSince(startedAt) < 1_000)
        assertEquals(1, server.paths().count { it == "/a.m3u8" })
    }

    @Test
    fun serverErrorOnTheOnlyPlaylist_isRetriedInPlace() {
        val only = server.audio("only")
        server.failFirst("/only.m3u8", times = 2, code = 502)
        controller.play(channel(only))
        awaitPlaying()
        assertTrue(states.none { it is PlaybackState.Retrying })
    }

    @Test
    fun missingSegmentDuringPlayback_isRetriedInsteadOfDroppingTheStream() {
        val good = server.audio("good")
        server.failFirst("/good/9.aac", times = 2, code = 404) // Loaded while the first segments play.
        controller.play(channel(good, server.audio("backup")))
        awaitPlaying()
        pump(45_000, stepMs = 50)
        assertTrue("$states", states.none { it is PlaybackState.Retrying })
        assertFalse(server.paths().contains("/backup.m3u8"))
    }

    // ------------------------------------------------------- Source health

    @Test
    fun failedSource_isSkippedUntilItsCooldownEnds() {
        val channel = channel(server.status("/a.m3u8", 404), server.audio("b"))
        fun startsWith() = server.paths().filter { it.endsWith(".m3u8") }.also { server.requests.clear() }

        controller.play(channel)
        awaitPlaying()
        assertEquals(listOf("/a.m3u8", "/b.m3u8"), startsWith())
        controller.retry()
        awaitPlaying()
        assertEquals("The backup starts right away", listOf("/b.m3u8"), startsWith())

        server.audio("a") // The preferred source recovers.
        controller.stop()
        pump(SourceHealth.FIRST_COOLDOWN_MS, stepMs = 1_000)
        controller.play(channel)
        awaitPlaying()
        assertEquals("Back to the preferred one", listOf("/a.m3u8"), startsWith())
    }

    @Test
    fun unconfirmedConnection_doesNotBlameTheSource() {
        connectivity.value = Connectivity.UNVERIFIED
        controller.play(channel(server.status("/a.m3u8", 404), server.audio("b")))
        awaitPlaying()
        connectivity.value = Connectivity.ONLINE
        server.audio("a")
        server.requests.clear()
        controller.retry()
        awaitPlaying()
        // A segment of the earlier stream may still be requested just before the retry.
        assertEquals("/a.m3u8", server.paths().first { it.endsWith(".m3u8") })
    }

    // -------------------------------------------------- Automatic recovery

    @Test
    fun allStreamsFailed_recoversByItselfWithoutTouchingTheScreen() {
        controller.play(channel(server.status("/a.m3u8", 404)))
        val failed = awaitFailed()
        states.clear()
        server.audio("a")
        awaitPlaying()
        assertEquals("No flicker, no lost focus", listOf(PlaybackState.Playing(failed.channel)), states)
    }

    @Test
    fun automaticRecovery_isBoundedAndStopsInTheBackground() {
        fun attempts() = server.paths().count { it == "/a.m3u8" }
        controller.play(channel(server.status("/a.m3u8", 404)))
        awaitFailed()
        pump(60 * 60_000, stepMs = 1_000)
        assertEquals(1 + SadePlayerController.RECOVERY_DELAYS_MS.size, attempts())
        assertTrue(controller.state.value is PlaybackState.Failed)

        controller.retry()
        awaitFailed()
        val before = attempts()
        controller.onBackground()
        pump(60 * 60_000, stepMs = 1_000)
        assertEquals(before, attempts())
    }

    @Test
    fun channelWithoutStreams_isNotRetried() {
        controller.play(channel())
        pump(60 * 60_000, stepMs = 1_000)
        assertNull(controller.player.value)
    }

    // ------------------------------------------------------------- Zapping

    @Test
    fun rapidZapping_loadsOnlyTheFirstAndTheLastChannel() {
        val channels = List(12) { channel(server.audio("c$it"), id = "c$it") }
        controller.play(channels[0], channels)
        awaitPlaying()
        server.requests.clear()
        repeat(10) {
            controller.next()
            assertEquals("Shown at once", "c${it + 1}", controller.state.value.channel?.id)
            // Only the first step loads at once; the next one would cancel a request still on its way.
            if (it == 0) server.awaitRequest("/c1.m3u8")
            pump(100)
        }
        awaitPlaying()
        assertEquals(PlaybackState.Playing(channels[10]), controller.state.value)
        assertEquals(listOf("/c1.m3u8", "/c10.m3u8"), server.paths().filter { it.endsWith(".m3u8") })
    }

    @Test
    fun singleZap_loadsWithoutDelay() {
        val channels = List(3) { channel(server.audio("c$it"), id = "c$it") }
        controller.play(channels[0], channels)
        awaitPlaying()
        pump(1_000)
        controller.next()
        assertEquals("In the same call", 1, controller.player.value!!.mediaItemCount)
        assertTrue(controller.player.value!!.currentMediaItem!!.localConfiguration!!.uri.toString().endsWith("c1.m3u8"))
    }

    // ------------------------------------------------------------- Timeout

    @Test
    fun silentServer_isAbandonedAfter8Seconds() {
        val channel = channel(server.hanging("/hang.m3u8"), server.audio("ok"))
        val startedAt = SystemClock.elapsedRealtime()
        controller.play(channel)
        pumpUntil("retrying") { states.any { it is PlaybackState.Retrying } }
        assertTrue("after ${elapsedSince(startedAt)} ms", elapsedSince(startedAt) in 8_000..8_200)
        awaitPlaying()
    }

    @Test
    fun silentStreams_get8SecondsEachAndTheLastOne20() {
        controller.play(channel(server.hanging("/1.m3u8"), server.hanging("/2.m3u8"), server.hanging("/3.m3u8")))
        val startedAt = SystemClock.elapsedRealtime()
        awaitFailed()
        assertTrue("after ${elapsedSince(startedAt)} ms", elapsedSince(startedAt) in 36_000..36_600)
    }

    @Test
    fun soleStream_isAskedAgainIfItsPlaylistDoesNotAnswer() {
        server.audio("only")
        controller.play(channel(server.hangFirst("/only.m3u8", times = 1)))
        val startedAt = System.nanoTime() // OkHttp gives up in real time, unlike the player.
        awaitPlaying(REAL_TIME)
        val seconds = (System.nanoTime() - startedAt) / 1e9
        assertTrue("after $seconds s", seconds < 6)
        assertTrue("$states", states.none { it is PlaybackState.Failed || it is PlaybackState.Retrying })
    }

    @Test
    fun soleStream_takesAnotherQualityIfOneDoesNotAnswer() {
        val master = server.video("tv", 720, 480)
        server.hanging("/tv/720.m3u8")
        controller.play(channel(master))
        pumpUntil("the other quality", REAL_TIME) { "/tv/480.ts" in server.paths() }
        assertTrue("$states", states.none { it is PlaybackState.Failed || it is PlaybackState.Retrying })
    }

    @Test
    fun soleStream_isAbandonedAfter20Seconds() {
        controller.play(channel(server.hanging("/hang.m3u8")))
        val startedAt = SystemClock.elapsedRealtime()
        awaitFailed()
        assertTrue("after ${elapsedSince(startedAt)} ms", elapsedSince(startedAt) in 20_000..20_400)
    }

    @Test
    fun streamWithABackup_isAskedAgainBeforeItIsLeft() {
        server.audio("first")
        controller.play(channel(server.hangFirst("/first.m3u8", times = 1), server.audio("backup")))
        val startedAt = System.nanoTime()
        awaitPlaying(REAL_TIME)
        val seconds = (System.nanoTime() - startedAt) / 1e9
        assertTrue("after $seconds s", seconds < 6)
        assertFalse("${server.paths()}", "/backup.m3u8" in server.paths())
    }

    @Test
    fun lastBackup_isAskedAgainIfItsPlaylistDoesNotAnswer() {
        server.audio("last")
        controller.play(channel(server.status("/gone.m3u8", 403), server.hangFirst("/last.m3u8", times = 1)))
        val startedAt = System.nanoTime()
        awaitPlaying(REAL_TIME)
        val seconds = (System.nanoTime() - startedAt) / 1e9
        assertTrue("after $seconds s", seconds < 6)
        assertTrue("$states", states.none { it is PlaybackState.Failed })
    }

    @Test
    fun serverErrorOnTheLastBackup_isRetriedInPlace() {
        server.audio("last")
        controller.play(channel(server.status("/gone.m3u8", 403), server.failFirst("/last.m3u8", times = 2, code = 502)))
        awaitPlaying()
        assertTrue("$states", states.none { it is PlaybackState.Failed })
    }

    @Test
    fun stallDuringPlayback_switchesStreamAfter8Seconds() {
        val hang = { MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE) }
        controller.play(channel(server.audio("bad", brokenFrom = 3, broken = hang), server.audio("ok")))
        awaitPlaying()
        pumpUntil("retrying") { states.any { it is PlaybackState.Retrying } }
        assertTrue("after ${elapsedSince(rebufferingSince)} ms", elapsedSince(rebufferingSince) in 7_900..8_200)
        awaitPlaying()
        assertTrue(server.paths().contains("/ok.m3u8"))
    }

    @Test
    fun singleStream_reconnectsAfterStablePlaybackBreaks() {
        // 32 seconds of content pass the stability threshold, then the source dies.
        controller.play(channel(server.audio("only", brokenFrom = 8)))
        awaitPlaying()
        pumpUntil("retrying") { states.any { it is PlaybackState.Retrying } }
        awaitPlaying()
        assertEquals(2, server.paths().count { it == "/only.m3u8" })
    }

    // ------------------------------------------------------------- Headers

    @Test
    fun headers_areSentOnEveryRequestOfTheirStreamOnly() {
        server.audio("ok")
        val streams = listOf(
            StreamSource(server.status("/a.m3u8", 403), "Agent-A", "https://a.example/"),
            StreamSource(server.status("/b.m3u8", 403), userAgent = "Agent-B"),
            StreamSource(server.status("/c.m3u8", 403), referer = "https://c.example/"),
            StreamSource(server.url("/ok.m3u8")),
        )
        controller.play(Channel("x", "X", "c", streams = streams))
        awaitPlaying()

        fun headers(prefix: String) = server.requests
            .filter { it.path!!.startsWith(prefix) }
            .map { it.getHeader("User-Agent") to it.getHeader("Referer") }
            .toSet()

        val default = server.requests.last().getHeader("User-Agent")
        assertTrue(default!!.startsWith("okhttp/"))
        assertEquals(setOf<Pair<String?, String?>>("Agent-A" to "https://a.example/"), headers("/a"))
        assertEquals(setOf<Pair<String?, String?>>("Agent-B" to null), headers("/b"))
        assertEquals(setOf<Pair<String?, String?>>(default to "https://c.example/"), headers("/c"))
        assertEquals(setOf<Pair<String?, String?>>(default to null), headers("/ok"))
    }

    @Test
    fun headers_coverSegmentsToo() {
        controller.play(
            Channel("x", "X", "c", streams = listOf(StreamSource(server.audio("ok"), "UA", "https://r/"))),
        )
        awaitPlaying()
        val segments = server.requests.filter { it.path!!.endsWith(".aac") }
        assertTrue(segments.isNotEmpty())
        assertTrue(segments.all { it.getHeader("User-Agent") == "UA" && it.getHeader("Referer") == "https://r/" })
    }

    // -------------------------------------------------------- List updates

    @Test
    fun updatedList_restartsFailedChannelWithItsNewAddress() {
        val old = channel(server.status("/old.m3u8", 404))
        val other = channel(server.audio("other"), id = "other")
        controller.play(old, listOf(old, other))
        awaitFailed()
        controller.updateChannels(listOf(old, other))
        assertTrue("unchanged: no useless retry", controller.state.value is PlaybackState.Failed)

        controller.updateChannels(listOf(channel(server.audio("new")), other))
        awaitPlaying()
        assertTrue(server.paths().contains("/new.m3u8"))
    }

    @Test
    fun updatedList_leavesPlaybackAloneUntilTheNextStart() {
        val a = channel(server.audio("a1"), id = "a")
        val b = channel(server.audio("b1"), id = "b")
        controller.play(a, listOf(a, b))
        awaitPlaying()
        states.clear()
        controller.updateChannels(listOf(channel(server.audio("a2"), id = "a"), channel(server.audio("b2"), id = "b")))
        pump(2_000)
        assertTrue("undisturbed", states.isEmpty())

        controller.next()
        awaitPlaying()
        assertTrue(server.paths().contains("/b2.m3u8"))
        assertFalse(server.paths().contains("/b1.m3u8"))
        controller.previous()
        awaitPlaying()
        assertTrue(server.paths().contains("/a2.m3u8"))
    }

    // ------------------------------------------------- Network & lifecycle

    @Test
    fun offline_isReportedAtOnceAndRecoversByItself() {
        connectivity.value = Connectivity.OFFLINE
        controller.play(channel(server.audio("ok")))
        assertEquals(FailureReason.OFFLINE, (controller.state.value as PlaybackState.Failed).reason)
        assertTrue(server.requests.isEmpty())

        connectivity.value = Connectivity.ONLINE
        awaitPlaying()
    }

    @Test
    fun networkLossDuringPlayback_isOfflineNotAChannelFault() {
        controller.play(channel(server.audio("bad", brokenFrom = 3), server.audio("ok")))
        awaitPlaying()
        connectivity.value = Connectivity.OFFLINE
        assertEquals(FailureReason.OFFLINE, awaitFailed().reason)
        assertFalse(server.paths().contains("/ok.m3u8"))
    }

    @Test
    fun wifiWithoutInternet_isReportedAsOffline() {
        connectivity.value = Connectivity.UNVERIFIED
        controller.play(channel(server.status("/a.m3u8", 404)))
        assertEquals(FailureReason.OFFLINE, awaitFailed().reason)
    }

    @Test
    fun background_stopsTrafficAndForegroundResumes() {
        controller.play(channel(server.audio("ok")))
        awaitPlaying()
        controller.onBackground()
        pump(500)
        val before = server.requests.size
        pump(60_000, stepMs = 500)
        assertEquals(before, server.requests.size)

        controller.onForeground()
        awaitPlaying()
        assertEquals(2, server.paths().count { it == "/ok.m3u8" })
    }

    @Test
    fun losingAudioToAnotherApp_pausesAndResumesOnRequest() {
        controller.play(channel(server.audio("ok")))
        awaitPlaying()
        val audio = RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java)
        shadowOf(audio).lastAudioFocusRequest.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        pumpUntil("paused") { controller.state.value is PlaybackState.Paused }
        assertEquals(listOf(PlaybackAction.RESUME), controller.state.value.actions)

        controller.perform(PlaybackAction.RESUME)
        awaitPlaying()
    }

    // ------------------------------------------------------ Pause and mute

    @Test
    fun pause_stopsTrafficAndResumeStartsAtTheLiveEdge() {
        server.audio("tv")
        controller.play(channel(server.live("tv", 0..5)))
        awaitPlaying()
        controller.pause()
        assertEquals(PlaybackState.Paused(controller.state.value.channel!!, byUser = true), controller.state.value)
        pump(500)
        server.requests.clear()
        pump(120_000, stepMs = 500)
        assertEquals("Neither buffer nor traffic grows", emptyList<String>(), server.paths())
        assertEquals(0L, controller.player.value!!.totalBufferedDuration)

        server.live("tv", 40..45)
        controller.resume()
        awaitPlaying()
        val segments = server.paths().mapNotNull { Regex("/tv/(\\d+)\\.aac").matchEntire(it)?.groupValues?.get(1)?.toInt() }
        assertTrue("$segments", segments.isNotEmpty() && segments.all { it in 40..45 })
    }

    @Test
    fun pauseWhileConnecting_suspendsFailoverUntilResumed() {
        controller.play(channel(server.hanging("/hang.m3u8"), server.audio("ok")))
        pump(4_000)
        controller.pause()
        pump(60_000, stepMs = 100)
        assertTrue("${controller.state.value}", controller.state.value is PlaybackState.Paused)
        assertTrue(states.none { it is PlaybackState.Retrying || it is PlaybackState.Failed })
        assertFalse(server.paths().contains("/ok.m3u8"))

        states.clear()
        val resumedAt = SystemClock.elapsedRealtime()
        controller.resume()
        pumpUntil("retrying") { states.any { it is PlaybackState.Retrying } }
        assertTrue("A full new timeout", elapsedSince(resumedAt) in 8_000..8_200)
        awaitPlaying()
    }

    @Test
    fun pauseDuringInPlaceRetries_isNotEndedByTheBrokenStream() {
        controller.play(channel(server.audio("bad", brokenFrom = 3), server.audio("ok")))
        awaitPlaying()
        pumpUntil("a failed segment") { server.paths().contains("/bad/3.aac") }
        controller.pause()
        pump(120_000, stepMs = 500)
        assertTrue(controller.state.value is PlaybackState.Paused)
        assertFalse(server.paths().contains("/ok.m3u8"))
    }

    @Test
    fun pauseRightAfterZapping_doesNotLoadTheChannel() {
        val channels = List(3) { channel(server.audio("c$it"), id = "c$it") }
        controller.play(channels[0], channels)
        awaitPlaying()
        controller.next()
        controller.next()
        controller.pause()
        pump(5_000)
        assertEquals(PlaybackState.Paused(channels[2], byUser = true), controller.state.value)
        assertFalse(server.paths().contains("/c2.m3u8"))
        controller.next() // Another channel starts, as always.
        awaitPlaying()
        assertEquals("c0", controller.state.value.channel?.id)
    }

    @Test
    fun pausedByTheUser_staysPausedWhenTheAppReturns() {
        controller.play(channel(server.audio("ok")))
        awaitPlaying()
        controller.togglePause()
        controller.onBackground()
        connectivity.value = Connectivity.OFFLINE
        controller.onForeground()
        connectivity.value = Connectivity.ONLINE
        pump(20_000, stepMs = 100)
        assertTrue(controller.state.value is PlaybackState.Paused)
        controller.togglePause()
        awaitPlaying()
    }

    @Test
    fun pauseAndResume_doNothingWhereTheyMakeNoSense() {
        controller.pause()
        assertEquals(PlaybackState.Idle, controller.state.value)
        controller.play(channel(server.audio("ok")))
        awaitPlaying()
        controller.resume() // The "play" key of a remote while it plays.
        pump(1_000)
        assertEquals(1, server.paths().count { it == "/ok.m3u8" })
    }

    @Test
    fun mute_outlivesChannelsPauseAndRebuiltPlayers_withoutTouchingTheDevice() {
        val audio = RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java)
        val deviceVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val channels = List(2) { channel(server.audio("c$it"), id = "c$it") }
        fun volume() = controller.player.value!!.volume
        controller.play(channels[0], channels)
        awaitPlaying()
        assertEquals(1f, volume())
        controller.toggleMute()
        assertTrue(controller.muted.value)
        assertEquals(0f, volume())

        controller.next()
        awaitPlaying()
        assertEquals(0f, volume())
        controller.pause()
        controller.resume()
        awaitPlaying()
        assertEquals(0f, volume())
        controller.stop()
        controller.configure(PlaybackMode.TV, controller.quality)
        controller.play(channels[0], channels)
        awaitPlaying()
        assertEquals("A new player", 0f, volume())

        controller.toggleMute()
        assertFalse(controller.muted.value)
        assertEquals(1f, volume())
        assertEquals(deviceVolume, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun nextAndPrevious_wrapAround() {
        val channels = listOf("a", "b", "c").map { channel(server.audio(it), id = it) }
        controller.play(channels[0], channels)
        controller.previous()
        assertEquals("c", controller.state.value.channel?.id)
        controller.next()
        assertEquals("a", controller.state.value.channel?.id)
        controller.next()
        assertEquals("b", controller.state.value.channel?.id)
        awaitPlaying()
        assertEquals("b", controller.state.value.channel?.id)
    }

    @Test
    fun reselectingTheCurrentChannel_keepsPlaying() {
        val channel = channel(server.audio("ok"))
        controller.play(channel)
        awaitPlaying()
        controller.play(channel.copy())
        pump(1_000)
        assertEquals(1, server.paths().count { it == "/ok.m3u8" })
    }

    // --------------------------------------------------------- Audio Boost

    private class FakeAudioBoost(
        val sessionId: Int,
        private val throwOnOps: Boolean = false,
    ) : AudioBoostEffect {
        val gains = mutableListOf<Int>()
        val enabledStates = mutableListOf<Boolean>()
        var released = false

        override fun setTargetGain(gainMb: Int) {
            if (throwOnOps) throw IllegalStateException("unsupported")
            gains += gainMb
        }

        override fun setEnabled(enabled: Boolean) {
            if (throwOnOps) throw IllegalStateException("unsupported")
            enabledStates += enabled
        }

        override fun release() {
            released = true
            if (throwOnOps) throw IllegalStateException("unsupported")
        }
    }

    private fun boostController(
        created: MutableList<FakeAudioBoost>,
        throwOnCreate: Boolean = false,
        throwOnOps: Boolean = false,
    ): SadePlayerController = SadePlayerController(
        context = RuntimeEnvironment.getApplication(),
        httpClient = { okhttp3.OkHttpClient() },
        connectivity = connectivity,
        metered = metered,
        scope = scope,
        renderersFactory = renderers,
        audioBoostFactory = { sessionId ->
            if (throwOnCreate) throw RuntimeException("no audiofx")
            FakeAudioBoost(sessionId, throwOnOps).also { created += it }
        },
    )

    @Test
    fun audioBoost_capsAt600mB_ignoresSessionZero_andRespectsMutePauseAndRebuild() {
        val created = mutableListOf<FakeAudioBoost>()
        val boost = boostController(created)
        try {
            val ch = channel(server.audio("boost"))
            boost.setAudioBoostEnabled(true)
            boost.onAudioSessionIdChanged(0)
            assertTrue("session 0 must never attach", created.isEmpty())

            boost.play(ch)
            pumpUntil("boost playing") { boost.state.value is PlaybackState.Playing }
            val beforeSessionChange = created.size
            boost.onAudioSessionIdChanged(42)
            assertEquals(beforeSessionChange + 1, created.size)
            if (beforeSessionChange > 0) {
                assertTrue("previous session effect must be released", created[beforeSessionChange - 1].released)
            }
            val effect42 = created.last()
            assertEquals(42, effect42.sessionId)
            assertEquals(listOf(600), effect42.gains)
            assertEquals(true, effect42.enabledStates.last())

            // Mute disables effect without releasing it
            boost.toggleMute()
            assertEquals(false, effect42.enabledStates.last())
            boost.toggleMute()
            assertEquals(true, effect42.enabledStates.last())

            // Pause releases effect completely
            boost.pause()
            assertTrue(effect42.released)

            // Resume & configure rebuild releases old effect
            boost.resume()
            pumpUntil("boost resumed") { boost.state.value is PlaybackState.Playing }
            val beforeResumeChange = created.size
            boost.onAudioSessionIdChanged(43)
            assertEquals(beforeResumeChange + 1, created.size)
            val effect43 = created.last()
            assertEquals(43, effect43.sessionId)
            assertEquals(true, effect43.enabledStates.last())

            boost.configure(PlaybackMode.TV, boost.quality)
            assertTrue("configure rebuild must release effect", effect43.released)
        } finally {
            boost.release()
        }
        assertTrue(created.all { it.released })
    }

    @Test
    fun audioBoost_handlesFactoryAndOperationExceptionsSafely() {
        val created = mutableListOf<FakeAudioBoost>()
        val failingCreate = boostController(created, throwOnCreate = true)
        try {
            failingCreate.setAudioBoostEnabled(true)
            failingCreate.onAudioSessionIdChanged(7)
            assertTrue(created.isEmpty())
        } finally {
            failingCreate.release()
        }

        val failingOps = boostController(created, throwOnOps = true)
        try {
            failingOps.setAudioBoostEnabled(true)
            failingOps.onAudioSessionIdChanged(8)
            assertEquals(1, created.size)
            failingOps.toggleMute()
            failingOps.setAudioBoostEnabled(false)
        } finally {
            failingOps.release()
        }
        assertTrue(created[0].released)
    }
}
