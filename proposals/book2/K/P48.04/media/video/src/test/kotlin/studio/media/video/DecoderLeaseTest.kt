package studio.media.video

import android.view.Surface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.ClipHost
import studio.media.video.host.DecoderLease
import studio.media.video.host.MediaVideoEngine
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind
import studio.platform.memory.PressureLevel

class DecoderLeaseTest {
    private val clip = ClipRef(AssetId("synthetic"), true, false, 240, 24)
    private var now = 0L
    private val host = Host()
    private val budget = MemoryBudget(DeviceTier.Lite)
    private val lease = DecoderLease(host, budget, decoderBytes = 4096L, pictureBytes = 512L)
    private val clock = FakeVideoEngine { now }
    private val engine = MediaVideoEngine(lease, clock)
    private val other = MediaVideoEngine(lease, FakeVideoEngine { now })

    private class Host : ClipHost {
        var available = true
        var held = 0
        var attempts = 0
        var clears = 0
        var picture: Int? = null
        val refunds = mutableListOf<Int>()
        var acquiredAt = -1
        var voice = false
        var note = false
        var screen = false

        override fun acquire(clip: ClipRef, frame: Int): Boolean {
            check(held == 0 && frame in 0 until clip.frameCount)
            attempts++
            if (!available) return false
            held++
            acquiredAt = frame
            return true
        }

        override fun release(frame: Int) {
            check(held == 1 && !voice && !screen)
            held--
            refunds += frame
            picture = frame
        }

        override fun releaseReplay(decoderFrame: Int, picture: Int) {
            check(this.picture == picture)
            release(decoderFrame)
            this.picture = picture
        }

        override fun clearPicture() {
            check(held == 0 && picture != null)
            clears++
            picture = null
        }

        override fun takeVoice(): Boolean {
            check(!voice && held == 1)
            voice = !note
            return voice
        }

        override fun dropVoice() {
            check(voice)
            voice = false
        }

        override fun keepScreenOn(enabled: Boolean) {
            check(enabled != screen)
            screen = enabled
        }
    }

    @Test
    fun twoHundredSeededLifecyclesShareOneLease() {
        repeat(200) { seed ->
            val random = Random(seed)
            var current: ClipPlayback? = null
            var stale: ClipPlayback? = null
            lease.foreground()
            repeat(96) {
                now += random.nextLong(1, 350)
                current?.frame()
                when (random.nextInt(11)) {
                    0, 1 -> {
                        stale = current
                        current = (if (random.nextBoolean()) engine else other).open(clip)
                        current.attach(Surface())
                        assertEquals(0, host.held)
                    }
                    2, 3 -> current?.play()
                    4 -> lease.background()
                    5 -> lease.foreground()
                    6 -> lease.pressure()
                    7 -> current?.detach()
                    8 -> current?.attach(Surface())
                    9 -> {
                        current?.close()
                        current = null
                    }
                    10 -> {
                        stale?.play()
                        stale?.detach()
                        stale?.close()
                    }
                }
                val playing = current?.state?.value == PlaybackState.Playing
                assertEquals(playing, host.screen, "seed $seed")
                assertEquals(playing, host.voice)
                assertEquals(if (playing) 1 else 0, host.held)
            }
            current?.close()
            assertEquals(0, host.held)
            assertEquals(0L, lease.bytes())
            assertFalse(host.screen || host.voice)
        }
        assertTrue(host.attempts > 200)
    }

    @Test
    fun pressureBackgroundAndSurfaceLossPreserveExactlyOnePicture() {
        val p = engine.open(clip)
        p.play()
        assertEquals(0, host.held)
        p.attach(Surface())
        p.play()
        repeat(3) { event ->
            now += 1125
            val expected = 27 * (event + 1)
            assertEquals(4608L, budget.check().remainingBytes)
            when (event) {
                0 -> lease.background()
                1 -> p.detach()
                2 -> budget.onPressure(PressureLevel.CRITICAL)
            }
            assertEquals(0, host.held)
            assertEquals(expected, host.picture)
            assertEquals(512L, budget.check().remainingBytes)
            now += 60_000
            if (event < 2) p.play()
            assertEquals(PlaybackState.Paused(expected), p.state.value)
            lease.foreground()
            if (event == 1) p.attach(Surface())
            assertEquals(expected, p.frame())
            p.play()
            assertEquals(expected, host.acquiredAt)
            assertEquals(expected, p.frame())
        }
        p.close()
        assertNull(host.picture)
        assertEquals(0L, budget.check().remainingBytes)
    }

    @Test
    fun voiceNoteAndFocusLossPauseTheClipAndClearTheWindowFlag() {
        val p = engine.open(clip)
        p.attach(Surface())
        p.play()
        now = 1000
        lease.voiceNoteStarting()
        host.note = true
        assertFalse(host.voice || host.screen)
        p.play()
        now += 3000
        assertEquals(0, host.held)
        assertEquals(PlaybackState.Paused(24), p.state.value)
        assertEquals(24, p.frame())
        host.note = false
        p.play()
        lease.focusLost()
        assertFalse(host.voice || host.screen)
        p.play()
        p.step(1)
        assertFalse(host.voice || host.screen)
        p.play()
        now += 10_000
        assertEquals(239, p.frame())
        assertFalse(host.voice || host.screen)
        assertEquals(0, host.held)
        p.play()
        assertEquals(0, host.acquiredAt)
        p.close()
    }

    @Test
    fun absentSizeAndRefusedLeaseStayInSilentStillsWithoutRetries() {
        host.available = false
        for (local in listOf(false, true)) {
            val p = engine.open(clip.copy(hasSmall = local))
            p.attach(Surface())
            p.play()
            now += 1500
            assertEquals(36, p.frame())
            assertEquals(24, clock.stillFrame())
            assertTrue(host.screen)
            assertFalse(host.voice)
            lease.pressure()
            p.play()
            p.close()
            assertEquals(0L, lease.bytes())
        }
        assertEquals(1, host.attempts)
    }

    @Test
    fun refusedMemoryDoesNotAskTheHostForALease() {
        val limited = MemoryBudget(DeviceTier.Lite)
        val owner = DecoderLease(host, limited, limited.hardBytes, 1)
        val p = MediaVideoEngine(owner, clock).open(clip)
        p.attach(Surface())
        p.play()
        assertEquals(0, host.attempts)
        assertEquals(0, clock.stillFrame())
        assertEquals(0L, owner.bytes())
        p.close()
    }

    private class Pictures : Pool {
        override val name = PoolKind.DECODED_PICTURES.id
        var resident = 1024L
        var unreadable: () -> Boolean = { false }
        override fun bytes() = if (unreadable()) -1L else resident
        override fun trim(toBytes: Long) {
            resident = minOf(resident, maxOf(128L, toBytes))
        }
    }

    @Test
    fun sharedPicturePoolCountsBothPinsOnceAndTrimsTheRest() {
        val images = Pictures()
        val shared = MemoryBudget(DeviceTier.Lite)
        val owner = DecoderLease(host, shared, 4096, 512, images)
        val p = MediaVideoEngine(owner, clock).open(clip)
        p.attach(Surface())
        p.play()
        assertEquals(5632L, shared.check().remainingBytes)
        shared.onPressure(PressureLevel.CRITICAL)
        assertEquals(640L, shared.check().remainingBytes)
        p.play()
        assertEquals(4736L, shared.check().remainingBytes)
        p.close()
        assertEquals(128L, shared.check().remainingBytes)
    }

    @Test
    fun decoderAndLastPictureEachRecordGrowthBeforeGivingBackBytes() {
        for (tier in DeviceTier.entries) for (excess in 0L..1L) {
            val images = Pictures()
            val shared = MemoryBudget(tier)
            val owner = DecoderLease(host, shared, 4096, 512, images)
            val p = MediaVideoEngine(owner, clock).open(clip)
            p.attach(Surface())
            p.play()
            images.resident = shared.hardBytes - 4608 + excess
            p.detach()
            assertEquals(shared.hardBytes + excess, shared.peakBytes)
            assertEquals(images.resident + 512, owner.bytes())
            assertEquals(0, host.picture)
            assertEquals(excess > 0, shared.check().requestStills)
            assertFalse(shared.check().requestStills)

            images.resident = shared.hardBytes - 512 + excess
            p.close()
            assertEquals(shared.hardBytes - 512 + excess, owner.bytes())
            assertNull(host.picture)
            assertEquals(excess > 0, shared.check().dropBackdrops)
            assertFalse(shared.check().dropBackdrops)
        }
    }

    @Test
    fun unreadableAccountingLeavesDecoderAndPictureAvailableForCleanupRetry() {
        val images = Pictures()
        val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
        val p = MediaVideoEngine(owner, clock).open(clip)
        p.attach(Surface())
        p.play()
        images.resident = -1
        assertFailsWith<IllegalArgumentException> { p.close() }
        assertEquals(1, host.held)
        assertFalse(host.voice || host.screen)
        images.resident = 128
        owner.pressure()
        assertEquals(0, host.held)
        images.resident = -1
        assertFailsWith<IllegalArgumentException> { p.close() }
        assertEquals(0, host.picture)
        images.resident = 128
        p.close()
        assertNull(host.picture)
        assertEquals(128L, owner.bytes())
    }

    @Test
    fun failedPostAcquireReadCannotSpendTheUnconfirmedDecoder() {
        val images = Pictures()
        val shared = MemoryBudget(DeviceTier.Lite)
        val owner = DecoderLease(host, shared, 4096, 512, images)
        val p = MediaVideoEngine(owner, clock).open(clip)
        p.attach(Surface())
        p.seekTo(27)
        images.unreadable = { host.held == 1 }
        assertFailsWith<IllegalArgumentException> { p.play() }
        now += 60_000
        assertFailsWith<IllegalArgumentException> { p.play() }
        assertFailsWith<IllegalArgumentException> { p.seekTo(39) }
        assertEquals(PlaybackState.Paused(27), p.state.value)
        assertEquals(1, host.attempts)
        assertFalse(host.voice || host.screen)

        images.unreadable = { false }
        images.resident = shared.hardBytes - 4607
        shared.onPressure(PressureLevel.CRITICAL)
        assertEquals(shared.hardBytes + 1, shared.peakBytes)
        assertEquals(27, host.picture)
        assertEquals(640L, owner.bytes())
        assertTrue(shared.check().requestStills)
        assertFalse(shared.check().requestStills)
        p.play()
        assertEquals(2, host.attempts)
        assertEquals(27, host.acquiredAt)
        assertTrue(host.voice && host.screen)
        p.close()
        assertEquals(128L, owner.bytes())
    }

    @Test
    fun interruptedCloseRetiresPlaybackBeforeEitherRefund() {
        for (decoderFirst in listOf(false, true)) {
            val images = Pictures()
            val shared = MemoryBudget(DeviceTier.Lite)
            val owner = DecoderLease(host, shared, 4096, 512, images)
            val viewer = MediaVideoEngine(owner, clock)
            val surface = Surface()
            val old = viewer.open(clip)
            old.attach(surface)
            old.play()
            val attempts = host.attempts
            val clears = host.clears
            now += 1125
            // Fail the decoder sample or only the next sample after its successful release.
            images.unreadable = { decoderFirst || host.held == 0 }
            assertFailsWith<IllegalArgumentException> { old.close() }
            assertEquals(if (decoderFirst) 1 else 0, host.held)
            assertEquals(if (decoderFirst) null else 27, host.picture)
            assertFailsWith<IllegalArgumentException> { viewer.open(clip) }
            now += 60_000
            old.play()
            old.attach(surface)
            old.seekTo(41)
            old.step(-1)
            assertEquals(27, old.frame())
            assertFalse(clock.attached || host.screen || host.voice)
            assertEquals(clears, host.clears)
            images.unreadable = { false }
            images.resident = 0
            assertEquals(if (decoderFirst) 4608L else 512L, owner.bytes())
            old.attach(surface)
            old.play()
            assertEquals(attempts, host.attempts)
            owner.pressure()
            assertEquals(27, host.picture)
            assertEquals(512L, owner.bytes())
            images.resident = shared.hardBytes - 511
            old.close()
            old.close()
            assertEquals(clears + 1, host.clears)
            assertEquals(shared.hardBytes + 1, shared.peakBytes)
            images.resident = 0
            assertTrue(shared.check().requestStills)
            assertFalse(shared.check().requestStills)
            assertEquals(0L, owner.bytes())
        }
    }

    @Test
    fun anEndObserverCanRetryCloseAndBorrowTheSameSurface() = runBlocking {
        val surface = Surface()
        for (failDecoder in listOf(false, true)) for (command in 0..3) {
            val images = Pictures().apply { resident = 0 }
            val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
            val viewer = MediaVideoEngine(owner, clock)
            val old = viewer.open(clip)
            old.attach(surface)
            old.play()
            val attempts = host.attempts
            val clears = host.clears
            host.refunds.clear()
            lateinit var fresh: ClipPlayback
            val observer = launch(Dispatchers.Unconfined) {
                old.state.collect {
                    if (it == PlaybackState.Ended) {
                        images.unreadable = { failDecoder || host.held == 0 }
                        assertFailsWith<IllegalArgumentException> { viewer.open(clip) }
                        assertNull(owner.active)
                        assertFalse(clock.attached || host.screen || host.voice)
                        images.unreadable = { false }
                        assertEquals(if (failDecoder) 4608L else 512L, owner.bytes())
                        fresh = viewer.open(clip.copy(fps = 25))
                        fresh.attach(surface)
                        fresh.seekTo(13)
                        fresh.play()
                    }
                }
            }
            now += 10_000
            when (command) {
                0 -> old.play()
                1 -> old.detach()
                2 -> old.attach(surface)
                else -> owner.pressure()
            }
            observer.cancel()
            old.close()
            assertTrue(owner.active === fresh)
            assertEquals(239, old.frame())
            assertEquals(13, fresh.frame())
            assertEquals(listOf(239), host.refunds)
            assertEquals(attempts + 1, host.attempts)
            assertEquals(clears + 1, host.clears)
            assertTrue(clock.attached && host.screen && host.voice)
            assertEquals(4608L, owner.bytes())
            fresh.close()
            assertEquals(listOf(239, 13), host.refunds)
            assertEquals(0L, owner.bytes())
            assertFalse(clock.attached || host.screen || host.voice)
        }
    }

    @Test
    fun interruptedObserverCloseWaitsForAnExplicitRetryAfterSeekOrPressure() = runBlocking {
        val surface = Surface()
        for (seek in listOf(true, false)) for (decoder in listOf(true, false)) {
            val images = Pictures().apply { resident = 0 }
            val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
            val viewer = MediaVideoEngine(owner, clock)
            val old = viewer.open(clip)
            old.attach(surface)
            old.play()
            host.refunds.clear()
            var failures = 0
            val observer = launch(Dispatchers.Unconfined) {
                old.state.collect {
                    if (it == PlaybackState.Ended) {
                        images.unreadable = {
                            (decoder || host.held == 0).also { blocked -> if (blocked) failures++ }
                        }
                        assertFailsWith<IllegalArgumentException> { viewer.open(clip) }
                    }
                }
            }
            now += 10_000
            try {
                if (seek) old.seekTo(3) else owner.pressure()
            } finally {
                observer.cancel()
            }
            assertEquals(1, failures)
            assertNull(owner.active)
            assertFalse(host.voice || host.screen || clock.attached)
            images.unreadable = { false }
            assertEquals(if (decoder) 4608L else 512L, owner.bytes())
            owner.pressure()
            assertEquals(listOf(239), host.refunds)
            assertEquals(512L, owner.bytes())
            val fresh = viewer.open(clip.copy(fps = 25))
            fresh.attach(surface)
            fresh.seekTo(13)
            fresh.play()
            old.close()
            assertEquals(239, old.frame())
            assertTrue(host.voice && host.screen && clock.attached)
            fresh.close()
            assertEquals(listOf(239, 13), host.refunds)
            assertEquals(0L, owner.bytes())
        }
    }

    @Test
    fun observerPressureDefersTheRefundUntilSeekHandsOffTheSurface() = runBlocking {
        val surface = Surface()
        for (command in 0..2) {
            val images = Pictures().apply { resident = 0 }
            val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
            val viewer = MediaVideoEngine(owner, clock)
            val old = viewer.open(clip)
            old.attach(surface)
            old.play()
            host.refunds.clear()
            var blocked = 0
            lateinit var fresh: ClipPlayback
            val observer = launch(Dispatchers.Unconfined) {
                old.state.collect {
                    if (it == PlaybackState.Paused(27)) {
                        images.unreadable = { ++blocked > 0 }
                        assertFailsWith<IllegalArgumentException> { owner.pressure() }
                    } else if (it == PlaybackState.Paused(3)) {
                        fresh = viewer.open(clip.copy(fps = 25))
                        fresh.attach(surface)
                        fresh.seekTo(13)
                        fresh.play()
                    }
                }
            }
            now += 1125
            try {
                when (command) {
                    0 -> owner.pressure()
                    1 -> old.seekTo(3)
                    else -> old.step(1)
                }
                assertEquals(1, blocked)
                assertEquals(PlaybackState.Paused(27), old.state.value)
                assertTrue(owner.releasePending && !host.voice && !host.screen)
                images.unreadable = { false }
                assertEquals(4608L, owner.bytes())
                old.seekTo(3)
            } finally {
                observer.cancel()
            }
            old.close()
            assertTrue(owner.active === fresh && host.voice && host.screen)
            assertEquals(listOf(27), host.refunds)
            assertEquals(13, fresh.frame())
            fresh.close()
            assertEquals(listOf(27, 13), host.refunds)
            assertEquals(0L, owner.bytes())
        }
    }

    @Test
    fun interruptedRetirementWaitsForAnExplicitRefundRetry() = runBlocking {
        val surface = Surface()
        for (end in listOf(false, true)) for (replace in listOf(false, true)) {
            for (decoder in listOf(true, false)) for (command in 0..2) {
                if (command == 2 && !decoder) continue // Pressure only returns the decoder.
                interruptRetirement(surface, end, replace, decoder, command)
            }
        }
    }

    private fun CoroutineScope.interruptRetirement(
        surface: Surface, end: Boolean, replace: Boolean, decoder: Boolean, command: Int,
    ) {
        val images = Pictures().apply { resident = 0 }
        val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
        val viewer = MediaVideoEngine(owner, clock)
        val old = viewer.open(clip)
        old.attach(surface)
        old.play()
        val frame = if (end) 239 else 27
        val attempts = host.attempts
        val clears = host.clears
        host.refunds.clear()
        var reads = 0
        val observer = launch(Dispatchers.Unconfined) {
            old.state.collect {
                if (it == PlaybackState.Ended || it is PlaybackState.Paused) {
                    assertFalse(clock.attached || host.voice || host.screen)
                    // Fail just once. A stale outer close could silently settle the debt.
                    images.unreadable = { (host.held == 1) == decoder && ++reads == 1 }
                    assertFailsWith<IllegalArgumentException> {
                        when (command) {
                            0 -> viewer.open(clip)
                            1 -> old.close()
                            else -> owner.pressure()
                        }
                    }
                }
            }
        }
        now += if (end) 10_000 else 1125
        try {
            if (replace) {
                val superseded = viewer.open(clip)
                superseded.attach(surface)
                superseded.play()
                assertEquals(0, superseded.frame())
                superseded.close()
            } else old.close()
        } finally {
            observer.cancel()
        }
        assertEquals(1, reads)
        images.unreadable = { false }
        assertNull(owner.active)
        assertEquals(if (decoder) 4608L else 512L, owner.bytes())
        assertEquals(clears, host.clears)
        assertEquals(attempts, host.attempts)
        assertFalse(clock.attached || host.voice || host.screen)
        if (command == 1) old.close()
        if (command == 2) {
            owner.pressure()
            assertEquals(listOf(frame), host.refunds)
            assertEquals(512L, owner.bytes())
            assertEquals(clears, host.clears)
        }
        val fresh = viewer.open(clip)
        assertEquals(listOf(frame), host.refunds)
        assertEquals(clears + 1, host.clears)
        assertEquals(0L, owner.bytes())
        fresh.attach(surface)
        fresh.seekTo(13)
        fresh.play()
        old.detach()
        old.close()
        assertEquals(frame, old.frame())
        assertTrue(clock.attached && host.voice && host.screen && owner.active === fresh)
        assertEquals(4608L, owner.bytes())
        fresh.close()
        assertEquals(listOf(frame, 13), host.refunds)
        assertEquals(0L, owner.bytes())
        assertFalse(clock.attached || host.voice || host.screen)
    }

    @Test
    fun openingInsideCloseKeepsTheNewestViewerEvenWhenAnOpenIsAlreadyPending() = runBlocking {
        val surface = Surface()
        for (end in listOf(false, true)) for (pending in listOf(false, true)) {
            val old = engine.open(clip)
            old.attach(surface)
            old.play()
            host.refunds.clear()
            lateinit var fresh: ClipPlayback
            val observer = launch(Dispatchers.Unconfined) {
                old.state.collect {
                    if (it == PlaybackState.Ended || it is PlaybackState.Paused) {
                        fresh = engine.open(clip.copy(fps = 25))
                        fresh.attach(surface)
                        fresh.seekTo(13)
                        fresh.play()
                    }
                }
            }
            now += if (end) 10_000 else 1_000
            if (pending) {
                val superseded = engine.open(clip)
                superseded.attach(surface)
                superseded.seekTo(9)
                superseded.play()
                assertEquals(0, superseded.frame())
                superseded.close()
            } else old.close()
            observer.cancel()
            assertTrue(lease.active === fresh)
            assertEquals(listOf(if (end) 239 else 24), host.refunds)
            assertTrue(clock.attached && host.voice && host.screen)
            assertEquals(13, fresh.frame())
            assertEquals(4608L, lease.bytes())
            fresh.close()
            assertEquals(0L, lease.bytes())
        }
    }

    @Test
    fun aPlayingObserverCanHandOffTheOnlyDecoderAndVoice() = runBlocking {
        val surface = Surface()
        val old = engine.open(clip)
        old.attach(surface)
        lateinit var fresh: ClipPlayback
        val observer = launch(Dispatchers.Unconfined) {
            old.state.collect {
                if (it == PlaybackState.Playing) {
                    fresh = other.open(clip)
                    fresh.attach(surface)
                    fresh.play()
                }
            }
        }
        old.play()
        observer.cancel()
        assertTrue(lease.active === fresh)
        assertFalse(clock.attached)
        assertEquals(listOf(0), host.refunds)
        assertTrue(host.voice && host.screen)
        fresh.close()
        assertEquals(0L, lease.bytes())
    }

    private fun CoroutineScope.replayAtEnd(command: (ClipPlayback) -> Unit): ClipPlayback {
        val p = engine.open(clip)
        p.attach(Surface())
        p.play()
        host.refunds.clear()
        val observer = launch(Dispatchers.Unconfined) {
            p.state.collect { if (it == PlaybackState.Ended) p.play() }
        }
        now += 10_000
        try {
            command(p)
        } finally {
            observer.cancel()
        }
        assertEquals(listOf(239), host.refunds)
        return p
    }

    @Test
    fun anEndObserverOwnsTheReplayAfterPauseStepOrSeek() = runBlocking {
        val commands = listOf<(ClipPlayback) -> Unit>({ it.pause() }, { it.step(3) }, { it.seekTo(17) })
        for (command in commands) {
            val attempts = host.attempts
            val p = replayAtEnd(command)
            assertEquals(PlaybackState.Playing, p.state.value)
            assertTrue(host.voice && host.screen)
            assertEquals(attempts + 2, host.attempts)
            assertEquals(0, host.acquiredAt)
            assertEquals(0, p.frame())
            assertEquals(4608L, lease.bytes())
            now += 1125
            p.pause()
            assertEquals(PlaybackState.Paused(27), p.state.value)
            assertFalse(host.voice || host.screen)
            p.close()
            assertEquals(listOf(239, 27), host.refunds)
            assertEquals(0L, lease.bytes())
        }
    }

    @Test
    fun pressureAndVoiceInterruptionRejectInlineReplayUntilTheyReturn() = runBlocking {
        val events = listOf<() -> Unit>({ lease.pressure() }, { lease.voiceNoteStarting() }, { lease.focusLost() })
        for (event in events) {
            val attempts = host.attempts
            val p = replayAtEnd { event() }
            assertEquals(PlaybackState.Ended, p.state.value)
            assertEquals(attempts + 1, host.attempts)
            assertFalse(host.voice || host.screen)
            assertEquals(512L, lease.bytes())
            p.play()
            assertEquals(0, p.frame())
            assertTrue(host.voice && host.screen)
            p.close()
            assertEquals(0L, lease.bytes())
        }
    }

    @Test
    fun criticalTrimDoesNotReenterAdmissionFromAnEndObserver() = runBlocking {
        val p = replayAtEnd { budget.onPressure(PressureLevel.CRITICAL) }
        assertEquals(PlaybackState.Ended, p.state.value)
        assertEquals(512L, budget.check().remainingBytes)
        assertFalse(host.voice || host.screen)
        p.close()
        assertEquals(0L, lease.bytes())
    }

    @Test
    fun anEndObserverCanReattachTheSameSurfaceWithoutRevivingTheOldCommand() = runBlocking {
        val surface = Surface()
        for (detach in listOf(false, true)) {
            val p = engine.open(clip)
            p.attach(surface)
            p.play()
            host.refunds.clear()
            val observer = launch(Dispatchers.Unconfined) {
                p.state.collect {
                    if (it == PlaybackState.Ended) {
                        p.attach(surface)
                        if (detach) p.play()
                    }
                }
            }
            now += 10_000
            try {
                if (detach) p.detach() else p.play()
            } finally {
                observer.cancel()
            }
            assertTrue(clock.attached)
            assertEquals(if (detach) PlaybackState.Playing else PlaybackState.Ended, p.state.value)
            assertEquals(detach, host.screen)
            assertEquals(detach, host.voice)
            assertEquals(listOf(239), host.refunds)
            p.close()
            assertEquals(0L, lease.bytes())
        }
    }

    @Test
    fun replacementDuringBudgetTrimCanOnlyGrowAfterTrimReturns() = runBlocking {
        val old = engine.open(clip)
        old.attach(Surface())
        old.play()
        lateinit var fresh: ClipPlayback
        val observer = launch(Dispatchers.Unconfined) {
            old.state.collect {
                if (it == PlaybackState.Ended) {
                    fresh = engine.open(clip)
                    fresh.attach(Surface())
                    fresh.play()
                }
            }
        }
        now += 10_000
        try {
            budget.onPressure(PressureLevel.CRITICAL)
        } finally {
            observer.cancel()
        }
        assertTrue(lease.active === fresh && clock.attached)
        assertEquals(PlaybackState.Ready, fresh.state.value)
        assertEquals(0L, lease.bytes())
        fresh.play()
        assertTrue(host.voice && host.screen)
        fresh.close()
        assertEquals(listOf(239, 0), host.refunds)
        assertEquals(0L, lease.bytes())
    }

    @Test
    fun endPollRetriesTheRefundBeforeReplayOrMovement() {
        val images = Pictures()
        val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
        val viewer = MediaVideoEngine(owner, clock)
        val retries = listOf<(ClipPlayback) -> Unit>(
            { it.frame() }, { it.play() }, { it.seekTo(17) }, { it.step(-1) }, { it.speed(0.5f) },
        )
        for (retry in retries) {
            val p = viewer.open(clip)
            p.attach(Surface())
            p.play()
            val attempts = host.attempts
            now += 10_000
            images.resident = -1
            assertFailsWith<IllegalArgumentException> { p.frame() }
            assertFailsWith<IllegalArgumentException> { retry(p) }
            assertEquals(PlaybackState.Ended, p.state.value)
            assertFalse(host.voice || host.screen)
            assertEquals(attempts, host.attempts)
            assertEquals(1, host.held)
            images.resident = 0
            assertEquals(4608L, owner.bytes())
            retry(p)
            assertEquals(239, host.picture)
            if (p.state.value != PlaybackState.Playing) {
                assertEquals(512L, owner.bytes())
                p.play()
            }
            assertEquals(attempts + 1, host.attempts)
            assertEquals(p.frame(), host.acquiredAt)
            assertTrue(host.screen && host.voice)
            p.close()
            assertEquals(0L, owner.bytes())
        }
    }

    @Test
    fun replayAfterFailedEndPollNeedsFreshFocusAndAdmission() {
        val images = Pictures()
        val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
        val p = MediaVideoEngine(owner, clock).open(clip)
        p.attach(Surface())
        p.play()
        now += 10_000
        images.resident = -1
        assertFailsWith<IllegalArgumentException> { p.play() }
        images.resident = 0
        host.note = true
        p.play()
        assertEquals(2, host.attempts)
        assertEquals(PlaybackState.Ended, p.state.value)
        assertEquals(512L, owner.bytes())
        assertFalse(host.voice || host.screen)
        host.note = false
        host.available = false
        p.play()
        assertEquals(3, host.attempts)
        assertEquals(0, clock.stillFrame())
        assertTrue(host.screen && !host.voice)
        p.close()
        assertEquals(0L, owner.bytes())
    }

    @Test
    fun unfinishedReplayReturnsZeroAndKeepsTheFinalPicture() {
        for (denyFocus in listOf(false, true)) {
            val images = Pictures().apply { resident = 0 }
            val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
            val p = MediaVideoEngine(owner, clock).open(clip)
            val surface = Surface()
            p.attach(surface)
            p.play()
            now += 10_000
            assertEquals(239, p.frame())
            host.refunds.clear()
            host.note = denyFocus
            var reads = 0
            val failAt = if (denyFocus) 3 else 1
            images.unreadable = { host.held == 1 && ++reads >= failAt }
            assertFailsWith<IllegalArgumentException> { p.play() }
            assertEquals(0, host.acquiredAt)
            assertFailsWith<IllegalArgumentException> { p.attach(surface) }
            assertFalse(host.voice || host.screen || clock.attached)
            assertEquals(PlaybackState.Ended, p.state.value)
            assertTrue(host.refunds.isEmpty())
            images.unreadable = { false }
            assertEquals(4608L, owner.bytes())
            p.attach(surface)
            assertEquals(listOf(0), host.refunds)
            assertEquals(239, host.picture)
            assertEquals(239, p.frame())
            assertEquals(512L, owner.bytes())
            host.note = false
            p.play()
            now += 1125
            owner.pressure()
            assertEquals(listOf(0, 27), host.refunds)
            assertEquals(27, host.picture)
            p.close()
            assertEquals(0L, owner.bytes())
        }
    }

    @Test
    fun failedDetachRetiresTheSurfaceBeforeAnyRetry() {
        val images = Pictures()
        val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
        for (end in listOf(false, true)) {
            val p = MediaVideoEngine(owner, clock).open(clip)
            val surface = Surface()
            p.attach(surface)
            p.play()
            val attempts = host.attempts
            now += if (end) 10_000 else 1125
            images.resident = -1
            assertFailsWith<IllegalArgumentException> { p.detach() }
            assertFalse(clock.attached)
            p.play()
            assertFalse(host.voice || host.screen)
            assertFailsWith<IllegalArgumentException> { p.attach(surface) }
            assertEquals(attempts, host.attempts)
            assertEquals(1, host.held)
            images.resident = 0
            p.attach(surface)
            assertEquals(if (end) 239 else 27, host.picture)
            assertEquals(512L, owner.bytes())
            p.play()
            assertEquals(attempts + 1, host.attempts)
            assertEquals(if (end) 0 else 27, host.acquiredAt)
            p.close()
            assertEquals(0L, owner.bytes())
        }
    }

    @Test
    fun failedMidClipRefundKeepsTheOldFrameUntilRelease() {
        val images = Pictures()
        val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
        val viewer = MediaVideoEngine(owner, clock)
        val interruptions = listOf<(ClipPlayback) -> Unit>({ it.detach() }, { owner.background() }, { owner.pressure() })
        for (interrupt in interruptions) {
            val p = viewer.open(clip)
            p.attach(Surface())
            p.play()
            val attempts = host.attempts
            now += 1125
            images.resident = -1
            assertFailsWith<IllegalArgumentException> { interrupt(p) }
            owner.foreground()
            assertFailsWith<IllegalArgumentException> { p.seekTo(17) }
            assertFailsWith<IllegalArgumentException> { p.step(1) }
            assertFailsWith<IllegalArgumentException> { p.frame() }
            if (clock.attached) assertFailsWith<IllegalArgumentException> { p.play() }
            assertEquals(PlaybackState.Paused(27), p.state.value)
            assertEquals(1, host.held)
            assertFalse(host.voice || host.screen)
            images.resident = 0
            p.seekTo(17)
            assertEquals(27, host.picture)
            assertEquals(512L, owner.bytes())
            if (!clock.attached) p.attach(Surface())
            p.play()
            assertEquals(attempts + 1, host.attempts)
            assertEquals(17, host.acquiredAt)
            p.close()
            assertEquals(0L, owner.bytes())
        }
    }

    @Test
    fun seekAndStepBeforeEndPollReturnTheDecoderAtTheLastFrame() {
        for (step in listOf(false, true)) {
            val p = engine.open(clip)
            p.attach(Surface())
            p.play()
            now += 10000
            if (step) p.step(-1) else p.seekTo(17)
            val target = if (step) 238 else 17
            assertEquals(PlaybackState.Paused(target), p.state.value)
            assertEquals(239, host.picture)
            assertEquals(512L, lease.bytes())
            assertFalse(host.screen || host.voice)
            p.play()
            assertEquals(target, host.acquiredAt)
            p.close()
            assertEquals(0L, lease.bytes())
        }
    }

    @Test
    fun movingOnTheLastLiveTickSamplesTheOldPositionOnlyOnce() {
        for (step in listOf(false, true)) {
            var tick = 0L
            val p = MediaVideoEngine(lease, FakeVideoEngine { tick++ }).open(clip)
            p.attach(Surface())
            p.play()
            tick = 9999L
            if (step) p.step(-1) else p.seekTo(17)
            assertEquals(if (step) 10000L else 10001L, tick)
            assertEquals(if (step) PlaybackState.Paused(238) else PlaybackState.Playing, p.state.value)
            assertEquals(1, host.held)
            assertEquals(!step, host.screen)
            assertEquals(!step, host.voice)
            p.close()
        }
    }

    @Test
    fun invalidMetadataAndStaleCallbacksCannotSpendOrDropALease() {
        val invalid = engine.open(clip.copy(fps = 0))
        invalid.attach(Surface())
        invalid.play()
        assertTrue(invalid.state.value is PlaybackState.Failed)
        assertEquals(0, host.attempts)
        val old = engine.open(clip)
        old.attach(Surface())
        old.play()
        now = 10_000
        old.pause()
        assertEquals(PlaybackState.Ended, old.state.value)
        assertEquals(0, host.held)
        val fresh = other.open(clip)
        fresh.attach(Surface())
        fresh.play()
        old.frame()
        old.seekTo(17)
        old.speed(0.5f)
        old.pause()
        old.detach()
        old.close()
        assertEquals(1, host.held)
        assertTrue(host.voice && host.screen)
        fresh.close()
    }

    @Test
    fun refusalSurvivesEitherFailedPostAcquisitionRead() {
        for (failAt in 1..2) {
            val images = Pictures().apply { resident = 0 }
            val owner = DecoderLease(host, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
            val p = MediaVideoEngine(owner, clock).open(clip)
            p.attach(Surface())
            p.seekTo(27)
            val before = host.attempts
            host.available = false
            var reads = 0
            images.unreadable = { host.attempts > before && ++reads == failAt }
            assertFailsWith<IllegalArgumentException> { p.play() }
            assertEquals(PlaybackState.Paused(27), p.state.value)
            assertEquals(24, clock.stillFrame())
            assertFalse(host.voice || host.screen)
            images.unreadable = { false }
            host.available = true
            p.play()
            now += 500
            assertEquals(39, p.frame())
            assertEquals(48, clock.stillFrame())
            assertEquals(before + 1, host.attempts)
            assertTrue(host.screen && !host.voice)
            p.close()
            assertEquals(0L, owner.bytes())
        }
    }
}
