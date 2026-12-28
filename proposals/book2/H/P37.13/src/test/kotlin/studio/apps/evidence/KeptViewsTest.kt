package studio.apps.evidence

import java.nio.ByteBuffer
import java.util.zip.CRC32
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.`object`.KeptViews
import studio.apps.evidence.`object`.KeptViews.Still
import studio.render.scene3d.api.ViewPose

internal class KeptViewsTest {
    private val states = mutableMapOf("a" to 70001, "b" to 12)
    private val full = "fixture.full"
    private val views = KeptViews(3, states, full)
    private val pose = ViewPose(359f, 0f, 3.25f, "a", -179f, 30f)
    private val pin = Long.MAX_VALUE
    private val other = 0L

    private class Fake(var current: ViewPose) {
        fun pose() = current

        fun restore(pose: ViewPose) {
            current = pose
        }
    }

    @Test
    fun keepRestoreAndRemoveStayLocalToOnePin() {
        val fake = Fake(pose)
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
        val fake = Fake(pose)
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
}
