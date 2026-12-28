package studio.media.video

import android.view.Surface
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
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
        var picture: Int? = null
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
            picture = frame
        }

        override fun clearPicture() {
            check(held == 0)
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

    @Test
    fun sharedPicturePoolCountsBothPinsOnceAndTrimsTheRest() {
        val images = object : Pool {
            override val name = PoolKind.DECODED_PICTURES.id
            var resident = 1024L
            override fun bytes() = resident
            override fun trim(toBytes: Long) {
                resident = minOf(resident, maxOf(128L, toBytes))
            }
        }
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
        old.pause()
        old.detach()
        old.close()
        assertEquals(1, host.held)
        assertTrue(host.voice && host.screen)
        fresh.close()
    }
}
