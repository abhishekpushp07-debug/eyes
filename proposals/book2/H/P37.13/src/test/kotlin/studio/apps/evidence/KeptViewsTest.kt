package studio.apps.evidence

import java.nio.ByteBuffer
import java.util.zip.CRC32
import java.util.concurrent.CancellationException
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.`object`.KeptViews
import studio.apps.evidence.`object`.KeptViews.Still
import studio.apps.evidence.`object`.keptViewSnapshot
import studio.render.scene3d.api.ViewPose

internal class KeptViewsTest {
    private val states = mutableMapOf("a" to 70001, "b" to 12)
    private val full = "fixture.full"
    private val views = KeptViews(3, states, full)
    private val pose = ViewPose(359f, 0f, 3.25f, "a", -179f, 30f)
    private val pin = Long.MAX_VALUE
    private val other = 0L

    @Test
    fun keepRestoreAndRemoveStayLocalToOnePin() {
        val fake = Viewer(pose)
        assertNull(views.keep(pin, fake.pose()))
        fake.current = ViewPose(-40f, -15f, 2f, "b", 9f, -23f)
        val changed = fake.pose()
        assertNull(views.keep(pin, fake.pose()))
        assertNull(views.keep(other, fake.pose()))
        val strip = views.strip(pin)
        assertTrue(views.restore(pin, 0, fake::restore))
        assertEquals(pose, fake.pose())
        assertTrue(views.remove(pin, 0))
        assertEquals(listOf(pose, changed), strip)
        assertEquals(listOf(changed), views.strip(pin))
        assertTrue(views.remove(pin, 0))
        assertTrue(views.strip(pin).isEmpty())
        assertEquals(listOf(changed), views.strip(other))
        assertFalse(views.restore(pin, 0, fake::restore))
        assertFalse(views.restore(other, -1, fake::restore))
        assertFalse(views.remove(other, 1))
        assertEquals(pose, fake.pose())
    }

    @Test
    fun bothPinsKeepSixAndTheSeventhReturnsTheSuppliedLineWithoutEviction() {
        for (key in listOf(pin, other)) {
            repeat(6) { assertNull(views.keep(key, pose.copy(yaw = it.toFloat()))) }
            val before = views.save(key)
            assertEquals(full, views.keep(key, pose))
            assertArrayEquals(before, views.save(key))
        }
        assertTrue(views.remove(pin, 1))
        assertNull(views.keep(pin, pose))
        assertEquals(pose, views.strip(pin).last())
        assertEquals(full, views.keep(other, pose))
    }

    @Test
    fun sixPosesRoundTripIn168BytesIncludingNullStateAndSignedZero() {
        val rows = List(6) { index ->
            pose.copy(
                yaw = index * -82.5f,
                state = listOf("a", "b", null)[index % 3],
                distance = 1.25f + index,
                lightElevation = (index * 36 - 90).toFloat(),
            )
        }
        rows.forEach { views.keep(pin, it) }
        states.clear()
        val bytes = views.save(pin)
        assertEquals(168, bytes.size)
        assertTrue(bytes.size < 300)
        val reloaded = KeptViews(3, mapOf("b" to 12, "a" to 70001), full)
        assertTrue(reloaded.load(pin, bytes))
        assertEquals(rows, reloaded.strip(pin))
        assertArrayEquals(bytes, reloaded.save(pin))
        bytes.fill(0)
        assertEquals(rows, reloaded.strip(pin))
        val fake = Viewer(pose)
        for ((index, value) in rows.withIndex()) {
            assertTrue(reloaded.restore(pin, index, fake::restore))
            assertEquals(value, fake.pose())
        }
    }

    @Test
    fun emptyRecordClearsOnlyItsOwnPin() {
        val empty = views.save(pin)
        assertEquals(24, empty.size)
        views.keep(pin, pose)
        views.keep(other, pose)
        assertTrue(views.load(pin, empty))
        assertTrue(views.strip(pin).isEmpty())
        assertEquals(listOf(pose), views.strip(other))
    }

    @Test
    fun malformedStateNumbersAndInvalidGeometryAreRejected() {
        for (codes in listOf(mapOf("a" to 0), mapOf("a" to -1), mapOf("a" to 1, "b" to 1), mapOf(" " to 1))) {
            assertThrows(IllegalArgumentException::class.java) { KeptViews(3, codes, full) }
        }
        val invalid = listOf(
            pose.copy(yaw = Float.NaN),
            pose.copy(pitch = 91f),
            pose.copy(distance = 0f),
            pose.copy(distance = Float.POSITIVE_INFINITY),
            pose.copy(state = "unknown"),
            pose.copy(lightAzimuth = Float.NEGATIVE_INFINITY),
            pose.copy(lightElevation = -91f),
        )
        invalid.forEach {
            assertThrows(IllegalArgumentException::class.java) { views.keep(pin, it) }
        }
        assertTrue(views.strip(pin).isEmpty())
    }

    @Test
    fun wrongPinRevisionOrUnknownStateNeverReplacesExistingRows() {
        views.keep(pin, pose)
        val bytes = views.save(pin)
        assertFalse(views.load(other, bytes))
        for (target in listOf(KeptViews(4, states, full), KeptViews(3, mapOf("b" to 12), full))) {
            val old = pose.copy(state = "b")
            target.keep(pin, old)
            assertFalse(target.load(pin, bytes))
            assertEquals(listOf(old), target.strip(pin))
        }
    }

    @Test
    fun everyTruncationAndEverySingleByteChangeIsRefusedAtomically() {
        repeat(6) { views.keep(pin, pose) }
        val bytes = views.save(pin)
        val target = KeptViews(3, states, full)
        val original = pose.copy(state = null)
        target.keep(pin, original)
        for (index in bytes.indices) {
            assertFalse(target.load(pin, bytes.copyOf(index)))
            val changed = bytes.copyOf()
            changed[index] = (changed[index].toInt() xor 1).toByte()
            assertFalse(target.load(pin, changed))
        }
        assertFalse(target.load(pin, bytes + 1.toByte()))
        assertEquals(listOf(original), target.strip(pin))
    }

    @Test
    fun validChecksumCannotOverrideInvalidLastRowOrShape() {
        repeat(6) { views.keep(pin, pose) }
        val target = KeptViews(3, states, full)
        target.keep(pin, pose)
        val invalid = listOf(
            0 to 99,
            16 to -1,
            16 to 5,
            16 to 7,
            140 to Float.NaN.toRawBits(),
            148 to 0,
            152 to 999,
        )
        for ((offset, value) in invalid) {
            val bytes = views.save(pin)
            val buffer = ByteBuffer.wrap(bytes)
            buffer.putInt(offset, value)
            val check = CRC32().apply { update(bytes, 0, bytes.size - 4) }
            buffer.putInt(bytes.size - 4, check.value.toInt())
            assertFalse(target.load(pin, bytes))
            assertEquals(listOf(pose), target.strip(pin))
        }
    }

    @Test
    fun stillsRespectStateAndWrapYawAcrossZeroDegrees() {
        views.keep(pin, pose)
        val near = Still("near", pose.copy(yaw = 1f))
        val far = Still("far", pose.copy(yaw = 320f))
        val wrongState = Still("wrong", pose.copy(state = "b"))
        val broken = Still("broken", pose.copy(distance = Float.NaN))
        val choices = listOf(wrongState, far, broken, near)
        assertEquals(near, views.nearestStill(pin, 0, choices))
        assertEquals(near, views.nearestStill(pin, 0, choices.reversed()))
        assertNull(views.nearestStill(pin, 0, listOf(wrongState, broken)))
        assertNull(views.nearestStill(pin, 0, emptyList()))
        assertNull(views.nearestStill(pin, 1, choices))
    }

    @Test
    fun stillRestoreOpensExactlyOneMatchingPictureAndDoesNothingWhenUnavailable() {
        views.keep(pin, pose)
        val opened = mutableListOf<Still>()
        val nearest = Still("selected", pose.copy(yaw = 0f))
        val others = listOf(Still("other", pose.copy(state = "b")))
        assertTrue(views.restoreStill(pin, 0, others + nearest) { opened.add(it) })
        assertFalse(views.restoreStill(pin, 0, others) { opened.add(it) })
        assertFalse(views.restoreStill(other, 0, listOf(nearest)) { opened.add(it) })
        assertEquals(listOf(nearest), opened)
        assertEquals(listOf(pose), views.strip(pin))
    }

    @Test
    fun atThePoleZoomLightAndStableIdBreakDirectionTies() {
        val pole = pose.copy(pitch = 90f)
        views.keep(pin, pole)
        val best = Still("a", pole.copy(yaw = 170f, lightAzimuth = 179f))
        val choices = listOf(
            Still("zoom", pole.copy(distance = 4f)),
            Still("light", pole.copy(lightAzimuth = -150f)),
            best.copy(id = "z"),
            best,
        )
        assertEquals(best, views.nearestStill(pin, 0, choices))
        assertEquals(best, views.nearestStill(pin, 0, choices.reversed()))
    }

    @Test
    fun atHighPitchSphericalDirectionWinsOverFlatAngleDifferences() {
        val high = pose.copy(yaw = 0f, pitch = 89f, state = null)
        views.keep(pin, high)
        val near = Still("near", high.copy(yaw = 180f))
        val far = Still("far", high.copy(pitch = 80f))
        assertEquals(near, views.nearestStill(pin, 0, listOf(far, near)))
    }

    private fun <T> start(block: suspend () -> T): () -> T {
        var outcome: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<T>) { outcome = result }
        })
        return { checkNotNull(outcome).getOrThrow() }
    }

    private fun runImmediate(block: suspend () -> Unit) = start(block)()

    private val stills = listOf(Still("other", pose.copy(state = "b")), Still("near", pose.copy(yaw = 0f)))
    private val events = mutableListOf<String>()
    private val render: suspend (ViewPose, Int, Int) -> IntArray? = { target, w, h ->
        events.add("render/${target.yaw}/${w}x$h")
        IntArray(w * h) { target.yaw.toInt() }
    }

    private suspend fun KeptViews.show(
        key: Long = pin,
        index: Int = 0,
        w: Int = 2,
        h: Int = 2,
        capture: (suspend (ViewPose, Int, Int) -> IntArray?)? = render,
    ) = drawThumbnail(key, index, w, h, stills, capture, { events.add("draw/${it[0]}") }, { events.add(it.id) })

    @Test fun exactPayloadBudgetEvictsLeastRecentlyDrawnBeforeSnapshot() = runImmediate {
        val cache = KeptViews(3, states, full, 32)
        repeat(6) { cache.keep(pin, pose.copy(yaw = it.toFloat())) }
        val saved = cache.save(pin)
        for (i in listOf(0, 1, 0, 2, 0, 1)) {
            assertTrue(cache.show(index = i) { p, w, h ->
                assertTrue(cache.thumbnailBytes <= 16)
                render(p, w, h)
            })
        }
        assertEquals(listOf("render/0.0/2x2", "render/1.0/2x2", "render/2.0/2x2", "render/1.0/2x2"),
            events.filter { it.startsWith("render") })
        assertEquals(32L, cache.thumbnailBytes)
        assertEquals(168, saved.size)
        assertArrayEquals(saved, cache.save(pin))
    }

    @Test fun undersizedOrImpossiblePayloadNeverStartsSnapshot() = runImmediate {
        val cache = KeptViews(3, states, full, 15)
        cache.keep(pin, pose)
        assertTrue(cache.show())
        assertTrue(cache.show(w = Int.MAX_VALUE, h = Int.MAX_VALUE))
        assertFalse(cache.show(w = -1, h = -1))
        assertFalse(cache.show(h = 0))
        assertFalse(cache.show(index = 1))
        assertEquals(listOf("near", "near"), events)
        assertEquals(0L, cache.thumbnailBytes)
    }

    @Test fun stillsModeBypassesLiveCacheAndBadFramesRemainRetryable() = runImmediate {
        val cache = KeptViews(3, states, full, 16)
        cache.keep(pin, pose)
        assertTrue(cache.show { _, _, _ -> null })
        assertTrue(cache.show { _, _, _ -> IntArray(3) })
        assertTrue(cache.show { _, _, _ -> error("lost") })
        assertEquals(0L, cache.thumbnailBytes)
        assertTrue(cache.show())
        assertTrue(cache.show(capture = null))
        assertEquals(listOf("near", "near", "near", "render/359.0/2x2", "draw/359", "near"), events)
    }

    @Test fun pinAndDimensionsSeparatePixelsAndOnlyValidReplacementFlushesPin() = runImmediate {
        val cache = KeptViews(3, states, full, 48)
        cache.keep(pin, pose)
        cache.keep(other, pose)
        cache.show()
        cache.show(other)
        cache.show(w = 1, h = 4)
        assertEquals(48L, cache.thumbnailBytes)
        assertFalse(cache.load(pin, byteArrayOf()))
        assertEquals(48L, cache.thumbnailBytes)
        assertTrue(cache.load(pin, cache.save(pin)))
        assertEquals(16L, cache.thumbnailBytes)
        cache.show(other)
        assertEquals(3, events.count { it.startsWith("render") })
        cache.remove(other, 0)
        assertEquals(0L, cache.thumbnailBytes)
    }

    @Test fun suspendedCaptureCannotRedrawOrRepopulateAfterTrimRemovalOrLoad() {
        for (action in listOf("trim", "remove", "load")) {
            val cache = KeptViews(3, states, full, 16)
            cache.keep(pin, pose)
            cache.keep(other, pose)
            lateinit var waiting: Continuation<IntArray?>
            val result = start { cache.show { _, _, _ -> suspendCoroutine { waiting = it } } }
            when (action) {
                "trim" -> cache.trimThumbnails()
                "remove" -> cache.remove(pin, 0)
                "load" -> cache.load(pin, cache.save(pin))
            }
            events.clear()
            runImmediate { assertTrue(cache.show(other)) }
            waiting.resume(IntArray(4))
            assertFalse(result())
            assertEquals(listOf("near"), events)
            assertEquals(0L, cache.thumbnailBytes)
            runImmediate { assertTrue(cache.show(other)) }
            assertEquals(16L, cache.thumbnailBytes)
        }
    }

    @Test fun cancellationReleasesCaptureWithoutDrawing() {
        val cache = KeptViews(3, states, full, 16)
        cache.keep(pin, pose)
        assertThrows(CancellationException::class.java) {
            runImmediate { cache.show { _, _, _ -> throw CancellationException() } }
        }
        assertTrue(events.isEmpty())
        runImmediate { assertTrue(cache.show()) }
        assertEquals(16L, cache.thumbnailBytes)
    }

    private class Viewer(var current: ViewPose) {
        var restores = 0
        var acceptRestore = true
        var frames = 0
        var pixels: suspend (Int, Int) -> IntArray? = { w, h -> IntArray(w * h) { current.yaw.toInt() } }
        fun pose() = current

        fun restore(pose: ViewPose) {
            restores++
            if (acceptRestore) current = pose
        }

        suspend fun snapshot(width: Int, height: Int): IntArray? {
            frames++
            return pixels(width, height)
        }
    }

    private val live = Viewer(pose.copy(yaw = 32f, state = "b", lightElevation = -20f))
    private val rig = Viewer(live.pose())
    private val cache = KeptViews(3, states, full, 24).apply { keep(pin, pose) }

    private fun bind(viewer: Viewer?) =
        keptViewSnapshot(live, viewer, Viewer::pose, Viewer::restore, Viewer::snapshot)

    @Test fun failedOffscreenAllocationUsesTheSameStateStillAndCanRetry() = runImmediate {
        val original = live.pose()
        rig.pixels = { _, _ -> throw OutOfMemoryError("thumbnail pixels") }
        assertTrue(cache.show(capture = bind(rig)))
        assertEquals(listOf("near"), events)
        assertEquals(0L, cache.thumbnailBytes)
        rig.pixels = { w, h -> IntArray(w * h) { 7 } }
        assertTrue(cache.show(capture = bind(rig)))
        assertEquals(listOf("near", "draw/7"), events)
        assertEquals(16L, cache.thumbnailBytes)
        assertEquals(original, live.pose())
    }

    @Test fun failedAllocationAfterTrimCannotDrawEvenTheFallback() {
        lateinit var waiting: Continuation<IntArray?>
        rig.pixels = { _, _ -> suspendCoroutine { waiting = it } }
        val result = start { cache.show(capture = bind(rig)) }
        cache.trimThumbnails()
        waiting.resumeWith(Result.failure(OutOfMemoryError("trimmed capture")))
        assertFalse(result())
        assertTrue(events.isEmpty())
        assertEquals(0L, cache.thumbnailBytes)
        runImmediate { assertTrue(cache.show()) }
        assertEquals(16L, cache.thumbnailBytes)
    }

    @Test fun unrelatedViewerErrorsStillPropagate() {
        rig.pixels = { _, _ -> throw AssertionError("broken viewer") }
        assertThrows(AssertionError::class.java) { runImmediate { cache.show(capture = bind(rig)) } }
        assertTrue(events.isEmpty())
        assertEquals(0L, cache.thumbnailBytes)
    }

    @Test fun absentOrSharedViewerUsesStillsEvenWithCachedPixels() = runImmediate {
        assertTrue(cache.show(capture = bind(rig)))
        assertTrue(cache.show(capture = bind(live)))
        assertTrue(cache.show(capture = bind(null)))
        assertEquals(listOf("draw/359", "near", "near"), events)
        assertEquals(0, live.restores)
        assertEquals(0, live.frames)
    }

    @Test fun suspendedViewerCapturesFullPoseAndLeavesPlayerFreeToMove() {
        lateinit var waiting: Continuation<IntArray?>
        val original = live.pose()
        rig.pixels = { width, height ->
            assertEquals(3, width)
            assertEquals(2, height)
            assertEquals(pose, rig.pose())
            suspendCoroutine { waiting = it }
        }
        val result = start { cache.show(w = 3, capture = bind(rig)) }
        assertEquals(original, live.pose())
        assertTrue(events.isEmpty())
        val next = original.copy(pitch = -70f)
        live.current = next
        waiting.resume(IntArray(6) { 7 })
        assertTrue(result())
        runImmediate { assertTrue(cache.show(w = 3, capture = bind(rig))) }
        assertEquals(listOf("draw/7", "draw/7"), events)
        assertEquals(next, live.pose())
        assertEquals(0, live.restores)
        assertEquals(1, rig.frames)
        assertEquals(24L, cache.thumbnailBytes)
    }

    @Test fun unsupportedPoseDoesNotRequestPixelsAndUnavailableSnapshotCanRetry() = runImmediate {
        rig.acceptRestore = false
        assertTrue(cache.show(capture = bind(rig)))
        assertEquals(0, rig.frames)
        rig.acceptRestore = true
        rig.pixels = { _, _ -> null }
        assertTrue(cache.show(capture = bind(rig)))
        assertEquals(0L, cache.thumbnailBytes)
        rig.pixels = { w, h -> IntArray(w * h) { 5 } }
        assertTrue(cache.show(capture = bind(rig)))
        assertEquals(listOf("near", "near", "draw/5"), events)
        assertEquals(2, rig.frames)
    }

    @Test fun changedStateOrLightDuringSuspensionCannotPoisonCache() {
        for (change in listOf(pose.copy(state = null), pose.copy(lightAzimuth = 0f))) {
            lateinit var waiting: Continuation<IntArray?>
            rig.pixels = { _, _ -> suspendCoroutine { waiting = it } }
            val result = start { cache.show(capture = bind(rig)) }
            rig.current = change
            waiting.resume(IntArray(4))
            assertTrue(result())
            assertEquals(0L, cache.thumbnailBytes)
        }
        assertEquals(listOf("near", "near"), events)
    }
}
