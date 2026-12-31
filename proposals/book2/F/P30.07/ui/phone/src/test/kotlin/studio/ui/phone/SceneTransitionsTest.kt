package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.script.model.PlaceDef
import studio.ui.phone.scene.LayerTransform
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.SceneTransitions

internal class SceneTransitionsTest {
    private val layer = PlaceSceneLayer(PlaceBackdrop(PlaceDef(PlaceId("hall"), "Hall")))
    private val time = StoryClock(460)

    @Test fun handlesRevokeOlderInputAndKeepTheSameVisitAndTime() {
        val visit = SceneTransitions(layer)
        assertTrue(visit.owns(layer))
        assertFalse(visit.owns(PlaceSceneLayer(layer.backdrop)))
        assertNull(visit.handle)
        assertEquals(SceneTransitions.Heading("Hall", time), visit.stage(true, "Hall", time))
        val first = checkNotNull(visit.handle)
        assertEquals(SceneTransitions.Target.PHONE, first.target)
        val oldTap = layer.bind { error("tap behind phone") }
        assertTrue(first.press())
        assertFalse(visit.showPlace)
        oldTap()
        val back = checkNotNull(visit.handle)
        assertEquals(SceneTransitions.Target.PLACE, back.target)
        assertTrue(back.press())
        assertTrue(visit.showPlace)
        assertFalse(first.press())
        assertFalse(back.press())
        assertNull(visit.stage(true, "Hall", time))
        val last = checkNotNull(visit.handle)
        val tap = layer.bind { error("tap after departure") }
        visit.leave()
        tap()
        assertNull(visit.handle)
        assertFalse(last.press())
        assertFalse(visit.showPlace)
        assertNull(visit.stage(true, "Hall", time))
        val next = SceneTransitions(layer)
        assertEquals(SceneTransitions.Heading("Hall", time), next.stage(true, "Hall", time))
    }

    @Test fun joinedAwaySpanRevokesTheHandleEvenIfThePhoneIsOpen() {
        val visit = SceneTransitions(layer)
        visit.stage(true, "Hall", time)
        assertTrue(checkNotNull(visit.handle).press())
        val back = checkNotNull(visit.handle)
        assertNull(visit.stage(false, "Hall", time))
        assertFalse(back.press())
        assertNull(visit.handle)
        assertTrue(visit.showPlace)
        assertNull(visit.stage(true, "Hall", time))
        assertEquals(SceneTransitions.Target.PHONE, visit.handle?.target)
    }

    @Test fun motionWritesOnlyRetainedLayerPropertiesInBothDirections() {
        for (inHand in listOf(true, false)) {
            val visit = SceneTransitions(layer)
            val heading = visit.stage(inHand, "Hall", time)
            if (!inHand) {
                assertNull(visit.handle)
                assertNull(heading?.time)
            }
            val phone = RecordingLayer()
            val place = RecordingLayer()
            val fractions = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
            for (entering in listOf(true, false)) {
                if (!entering) visit.leave()
                for (fraction in if (entering) fractions else fractions.reversed()) {
                    visit.transform(fraction, false, true, phone)
                    visit.transform(fraction, false, false, place)
                }
            }
            for (frames in listOf(phone.frames, place.frames)) {
                assertEquals(10, frames.size)
                assertEquals(frames.reversed(), frames)
                assertTrue(frames.all { it.first in 0f..1f })
            }
            assertEquals(Triple(1f, 1f, 0f), phone.frames.first())
            assertEquals(Triple(1f, 1f, 0f), place.frames[4])
            if (inHand) {
                assertEquals(Triple(0.5f, 0.96f, 0.45f), phone.frames[2])
                assertEquals(Triple(0.5f, 1f, 0f), place.frames[2])
            } else {
                assertEquals(Triple(0f, 1f, 0f), phone.frames[2])
                assertEquals(Triple(0f, 1f, 0f), place.frames[2])
            }
        }
    }

    @Test fun reducedMotionCutsAndInvalidProgressIsBounded() {
        for (inHand in listOf(true, false)) {
            val visit = SceneTransitions(layer)
            assertNull(visit.stage(inHand, null, time))
            val output = RecordingLayer()
            visit.transform(0.1f, true, true, output)
            visit.transform(0.1f, true, false, output)
            visit.leave()
            visit.transform(0.9f, true, true, output)
            visit.transform(0.9f, true, false, output)
            assertEquals(listOf(0f, 1f, 1f, 0f), output.frames.map { it.first })
            assertTrue(output.frames.all { it.second == 1f && it.third == 0f })
            for (invalid in listOf(Float.NaN, Float.POSITIVE_INFINITY, -10f, 10f)) {
                visit.transform(invalid, false, false, output)
                assertTrue(output.frames.last().first in 0f..1f)
            }
        }
    }

    @Test fun interruptedMotionCutsToTheCurrentTargetWithoutExposingThePhoneWhileAway() {
        val visit = SceneTransitions(layer)
        val output = RecordingLayer()
        fun assertCut(toPhone: Boolean) {
            for (fraction in listOf(Float.NaN, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)) {
                for (phone in listOf(true, false)) {
                    visit.transform(fraction, false, phone, output)
                    assertEquals(Triple(if (phone == toPhone) 1f else 0f, 1f, 0f), output.frames.last())
                }
            }
        }

        visit.stage(true, "Hall", time)
        assertTrue(checkNotNull(visit.handle).press())
        val back = checkNotNull(visit.handle)
        visit.transform(0.5f, false, true, output)
        assertEquals(Triple(0.5f, 0.96f, 0.45f), output.frames.last())
        assertNull(visit.stage(false, "Hall", time))
        assertCut(toPhone = false)
        assertFalse(back.press())
        assertNull(visit.handle)
        assertNull(visit.stage(true, "Hall", time))
        assertCut(toPhone = false)
        assertTrue(checkNotNull(visit.handle).press())
        assertCut(toPhone = true)
        assertTrue(checkNotNull(visit.handle).press())
        assertCut(toPhone = false)
        visit.leave()
        assertCut(toPhone = true)
    }

    private class RecordingLayer : LayerTransform {
        val frames = mutableListOf<Triple<Float, Float, Float>>()
        override fun set(alpha: Float, scale: Float, shift: Float) {
            frames += Triple(alpha, scale, shift)
        }
    }
}
