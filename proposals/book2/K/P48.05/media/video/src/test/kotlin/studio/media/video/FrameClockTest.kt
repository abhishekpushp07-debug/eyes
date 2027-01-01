package studio.media.video

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.media.video.host.ExactSeek
import studio.media.video.host.FrameClock

class FrameClockTest {
    @Test
    fun everyFrameOfTwoMinutesStartsOnItsFirstWholeMillisecond() {
        for (fps in listOf(24, 25, 30)) {
            val clock = FrameClock(fps * 120, fps)
            assertEquals(120_000L, clock.durationMs)
            repeat(clock.frameCount) { frame ->
                val start = clock.millisAt(frame)
                assertEquals(frame, clock.frameAt(start))
                if (frame > 0) assertEquals(frame - 1, clock.frameAt(start - 1))
            }
            repeat(120_000) { ms -> assertEquals(ms * fps / 1000, clock.frameAt(ms.toLong())) }
        }
    }

    @Test
    fun timeAndFrameClampBeforeArithmetic() {
        val clock = FrameClock(Int.MAX_VALUE, 24)
        assertEquals(0, clock.frameAt(Long.MIN_VALUE))
        assertEquals(0L, clock.millisAt(Int.MIN_VALUE))
        assertEquals(42L, clock.millisAt(1))
        assertEquals(Int.MAX_VALUE - 1, clock.frameAt(Long.MAX_VALUE))
        assertEquals(Int.MAX_VALUE - 1, clock.frameAt(clock.millisAt(Int.MAX_VALUE)))
        assertEquals(0, FrameClock(1, 30).frameAt(34))
        assertFailsWith<IllegalArgumentException> { FrameClock(0, 24) }
        assertFailsWith<IllegalArgumentException> { FrameClock(1, 0) }
        assertFailsWith<IllegalArgumentException> { FrameClock(2, 1001) }
    }

    @Test
    fun fiftyDragTargetsCoalesceAndTheLastCompletesExactly() {
        val seek = ExactSeek(FrameClock(600, 30), IntArray(40) { it * 15 })
        seek.seekTo(17, dragging = true)
        val first = assertNotNull(seek.poll())
        assertTrue(first.scrubbing)
        for (i in 1 until 50) seek.seekTo(17 + i * 11, dragging = true)
        assertFalse(seek.accept(first, 17))
        assertEquals(0, seek.displayed)
        assertEquals(556, seek.target)
        seek.finishDrag()
        val last = assertNotNull(seek.poll())
        assertFalse(last.scrubbing)
        assertNull(seek.poll())
        assertEquals(555, last.keyFrame)
        assertEquals(556, last.target)
        assertFalse(seek.accept(last, 555))
        assertFalse(seek.accept(last, 557))
        assertTrue(seek.accept(last, 556))
        assertFalse(seek.accept(first, 17))
        assertFalse(seek.accept(last, 556))
        assertEquals(556, seek.displayed)
    }

    @Test
    fun liftingAfterPreviewRequiresAFreshConfirmationEvenAtTheSameFrame() {
        val seek = ExactSeek(FrameClock(12, 24), intArrayOf(0))
        seek.seekTo(9, dragging = true)
        val preview = assertNotNull(seek.poll())
        assertTrue(seek.accept(preview, 9))
        seek.finishDrag()
        val exact = assertNotNull(seek.poll())
        assertFalse(seek.accept(preview, 9))
        assertFalse(exact.scrubbing)
        assertTrue(seek.accept(exact, 9))
    }

    @Test
    fun retirementRejectsQueuedWorkAndLateFramesDuringAnIdenticalRetry() {
        val clock = FrameClock(120, 24)
        val keys = IntArray(10) { it * 12 }
        for (command in 0..2) for (queued in listOf(false, true)) {
            val old = ExactSeek(clock, keys, initialFrame = 27)
            old.speed(0.5f)
            when (command) {
                0 -> old.seekTo(39, dragging = true)
                1 -> {
                    old.seekTo(39, dragging = true)
                    old.finishDrag()
                }
                else -> old.step(12)
            }
            val late = if (queued) null else assertNotNull(old.poll())
            old.retire()
            old.retire()
            assertNull(old.poll())
            assertEquals(27, old.target)

            val fresh = ExactSeek(clock, keys, old.displayed)
            fresh.seekTo(39)
            val current = assertNotNull(fresh.poll())
            if (late != null) {
                assertFalse(old.accept(late, 39))
                assertFalse(fresh.accept(late, 39))
            }
            old.finishDrag()
            old.step(1)
            old.seekTo(39, dragging = true)
            old.speed(1f)
            assertNull(old.poll())
            assertEquals(27, old.target)
            assertEquals(27, old.displayed)
            assertEquals(0.5f, old.speed)
            assertFalse(old.accept(current, 39))
            assertTrue(fresh.accept(current, 39))
            assertEquals(39, fresh.displayed)
        }
    }

    @Test
    fun nestedReplacementCanLeaveOnlyThePictureChargedBeforeRetirementReturns() {
        val clock = FrameClock(120, 24)
        val keys = IntArray(10) { it * 12 }
        val old = Any()
        val next = Any()
        var viewer: Any? = old
        val active = ExactSeek(clock, keys, 27) { viewer === old }
        val queued = ExactSeek(clock, keys, 27) { viewer === old }
        active.seekTo(39)
        queued.step(12)
        val late = assertNotNull(active.poll())

        // The decoder has returned. A failed picture refund leaves no active viewer.
        viewer = null
        assertFalse(active.accept(late, 39))
        assertNull(queued.poll())
        assertEquals(27, active.displayed)
        assertEquals(27, queued.target)
        val superseded = ExactSeek(clock, keys) { viewer === next }
        superseded.seekTo(39)

        viewer = next
        assertNull(superseded.poll())
        val fresh = ExactSeek(clock, keys, 27) { viewer === next }
        fresh.seekTo(39)
        val exact = assertNotNull(fresh.poll())
        assertFalse(fresh.accept(late, 39))
        assertFalse(active.accept(late, 39))
        assertTrue(fresh.accept(exact, 39))
        assertEquals(39, fresh.displayed)
    }

    @Test
    fun sameViewerReplayCannotAcceptTheLastExactFrameFromThePreviousDecoder() {
        val clock = FrameClock(120, 24)
        val keys = IntArray(10) { it * 12 }
        var decoder: Any? = null
        fun owner(at: Int) = ExactSeek.forDecoder(clock, keys, at) { decoder }
        val unbound = owner(0)
        decoder = String(charArrayOf('a'))
        unbound.step(1)
        assertNull(unbound.poll())
        val old = owner(27)
        val queued = owner(27)
        old.seekTo(39, dragging = true)
        old.finishDrag()
        val late = assertNotNull(old.poll())
        assertFalse(late.scrubbing)

        // No call on either old owner until a distinct but equal token is already live.
        decoder = String(charArrayOf('a'))
        queued.step(12)
        assertNull(queued.poll())
        assertFalse(old.accept(late, 39))
        assertEquals(27, old.displayed)
        val fresh = owner(0)
        fresh.seekTo(39)
        val current = assertNotNull(fresh.poll())
        assertFalse(fresh.accept(late, 39))
        assertTrue(fresh.accept(current, 39))
        assertEquals(39, fresh.displayed)
    }

    @Test
    fun trimRetiresTheOwnerEvenOnAnIdlePollOrAnIntermediatePicture() {
        val clock = FrameClock(120, 24)
        val keys = IntArray(10) { it * 12 }
        val token = Any()
        for (event in 0..3) {
            var visible = true
            val owner = ExactSeek.forDecoder(clock, keys, 27) { if (visible) token else null }
            owner.seekTo(39)
            val late = if (event == 0) null else assertNotNull(owner.poll())
            visible = false
            when (event) {
                0, 1 -> assertNull(owner.poll())
                2 -> assertFalse(owner.accept(assertNotNull(late), 38))
                else -> assertFalse(owner.accept(assertNotNull(late), 39))
            }
            visible = true
            if (late != null) assertFalse(owner.accept(late, 39))
            owner.step(1)
            assertNull(owner.poll())
            assertEquals(27, owner.target)
            assertEquals(27, owner.displayed)
        }
    }

    @Test
    fun irregularKeysSelectTheClosestPrecedingStartIncludingTheKeyItself() {
        val keys = intArrayOf(0, 4, 16, 24)
        val seek = ExactSeek(FrameClock(35, 25), keys)
        keys.fill(0)
        for (target in 34 downTo 0) {
            seek.seekTo(target)
            val request = assertNotNull(seek.poll())
            assertEquals(listOf(0, 4, 16, 24).last { it <= target }, request.keyFrame)
            for (frame in request.keyFrame..target) {
                assertEquals(frame == target, seek.accept(request, frame))
            }
            assertEquals(target, seek.displayed)
        }
    }

    @Test
    fun stepsAccumulateAcrossPendingRequestsAndClampAtBothEnds() {
        val seek = ExactSeek(FrameClock(24, 24), intArrayOf(0, 12), initialFrame = 11)
        seek.step(1)
        val next = assertNotNull(seek.poll())
        assertEquals(12, next.keyFrame)
        assertTrue(seek.accept(next, 12))
        seek.step(-1)
        val back = assertNotNull(seek.poll())
        assertEquals(0, back.keyFrame)
        assertTrue(seek.accept(back, 11))
        repeat(10) { seek.step(1) }
        assertTrue(seek.accept(assertNotNull(seek.poll()), 21))
        seek.step(Int.MAX_VALUE)
        assertTrue(seek.accept(assertNotNull(seek.poll()), 23))
        seek.step(Int.MIN_VALUE)
        assertTrue(seek.accept(assertNotNull(seek.poll()), 0))
    }

    @Test
    fun invalidOrWidelySpacedKeysAreRefusedIncludingTheTail() {
        val clock = FrameClock(26, 25)
        for (keys in listOf(
            intArrayOf(), intArrayOf(1, 13, 25), intArrayOf(0, 12, 12, 24), intArrayOf(0, 12, 11, 23),
            intArrayOf(0, 12, 24, 26), intArrayOf(0, 13, 25), intArrayOf(0, 12),
        )) {
            assertFailsWith<IllegalArgumentException> { ExactSeek(clock, keys) }
        }
    }

    @Test
    fun onlyNormalAndHalfSpeedAreRequestedAtOriginalPitch() {
        val seek = ExactSeek(FrameClock(1, 24), intArrayOf(0))
        assertEquals(1f, seek.speed)
        seek.speed(0.5f)
        for (invalid in listOf(0f, -1f, 2f, Float.NaN, Float.POSITIVE_INFINITY)) {
            seek.speed(invalid)
            assertEquals(0.5f, seek.speed)
            assertEquals(1f, seek.pitch)
        }
        seek.speed(1f)
        assertEquals(1f, seek.speed)
        assertEquals(1f, seek.pitch)
    }
}
