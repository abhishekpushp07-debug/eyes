package studio.apps.evidence

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.StateSwitch
import studio.apps.evidence.`object`.StateSwitch.State
import studio.apps.evidence.`object`.StateSwitch.Still
import studio.render.scene3d.api.ViewPose

class StateSwitchTest {
    private val a = ViewPose(179f, 5f, 2f, "z", 70f, 35f)
    private val b = a.copy(state = "a")
    private val first = State("z", "T0", listOf(Still("0", a), Still("1", a.copy(yaw = 90f))))
    private val second = State("a", "T1", listOf(Still("2", b.copy(yaw = 150f)), Still("3", b.copy(yaw = -179f))))
    private val states = listOf(first, second)
    private fun viewer(live: Boolean = true, cut: Boolean = false) = StateSwitch("p", states, a, live, cut)

    @Test fun boundOrderAndTimedFrames() {
        val v = viewer()
        assertEquals(listOf("z" to "T0", "a" to "T1"), v.choices.map { it.id to it.label })
        assertEquals(a, v.frame()!!.shown.pose)
        assertTrue(v.select("a"))
        val mid = v.frame(110)!!
        assertEquals(a, mid.shown.pose)
        assertEquals(b, mid.incoming!!.pose)
        assertEquals(.5f, mid.fraction)
        assertSame(mid, v.frame(70))
        assertNotNull(v.frame(219)!!.incoming)
        val end = v.frame(220)!!
        assertEquals(b, end.shown.pose)
        assertNull(end.incoming)
        assertNull(end.shown.still)
        v.useStills()
        assertEquals("3", v.frame()!!.shown.still)
    }

    @Test fun sameQuestionAndTargetFromEitherLayerAndMode() {
        for (live in listOf(true, false)) {
            val v = viewer(live)
            val hits = mutableListOf<Pair<String, String>>()
            val seen = mutableListOf<String?>()
            fun pick(x: Float) = v.pick(v.frame()!!, x, {
                seen.add(it.pose.state)
                if (it.still == null) "h" else mapOf("0" to "h", "3" to "h")[it.still]
            }) { pin, part -> hits.add(pin to part) }
            assertTrue(pick(.2f))
            v.select("a")
            v.frame(110)
            assertTrue(pick(.49f))
            assertTrue(pick(.5f))
            v.frame(220)
            assertTrue(pick(.8f))
            assertEquals(listOf("z", "a", "z", "a"), seen)
            assertEquals(List(4) { "p" to "h" }, hits)
        }
    }

    @Test fun holdReverseCancelAndCommitAcrossLoss() {
        val v = viewer()
        assertTrue(v.scrub("a", .9f))
        assertEquals(.9f, v.frame(800)!!.fraction)
        assertTrue(v.scrub("a", .3f))
        v.useStills()
        val fallback = v.frame()!!
        assertEquals(.3f, fallback.fraction)
        assertEquals("0", fallback.shown.still)
        assertEquals("3", fallback.incoming!!.still)
        v.release(false)
        assertEquals("0", v.frame()!!.shown.still)
        v.scrub("a", 2f)
        assertEquals(1f, v.frame()!!.fraction)
        v.release(true)
        assertEquals("3", v.frame()!!.shown.still)
    }

    @Test fun reduceMotionCutsAndNeverMovesTheDivider() {
        val v = viewer(cut = true)
        v.select("a")
        assertEquals(b, v.frame()!!.shown.pose)
        assertNull(v.frame()!!.incoming)
        v.scrub("z", .6f)
        assertEquals(0f, v.frame(220)!!.fraction)
        v.release(true)
        assertEquals(a, v.frame()!!.shown.pose)
    }

    @Test fun nearestRespectsStatePitchAndUpdatedAngle() {
        val v = viewer(false, true)
        v.select("a")
        assertEquals("3", v.frame()!!.shown.still)
        val polar = b.copy(pitch = 90f)
        val other = second.copy(stills = listOf(
            Still("wrong", a.copy(pitch = 90f)), Still("far", b), Still("near", polar.copy(yaw = 0f)),
        ))
        val w = StateSwitch("p", listOf(first, other), a, true)
        assertTrue(w.updatePose(polar.copy(state = "z")))
        w.select("a")
        w.useStills()
        assertEquals("near", w.frame(220)!!.shown.still)
    }

    @Test fun repeatedLabelsKeepBoundIdsThroughViewerLoss() {
        for (label in listOf("T0", " T0 ")) {
            val v = StateSwitch("p", listOf(first, second.copy(label = label)), a, true)
            assertEquals(listOf("z" to "T0", "a" to label), v.choices.map { it.id to it.label })
            assertFalse(v.select(label))
            assertTrue(v.select("a"))
            v.frame(110)
            v.useStills()
            val mid = v.frame()!!
            assertEquals("0", mid.shown.still)
            assertEquals("3", mid.incoming!!.still)
            assertEquals("a", v.frame(220)!!.shown.pose.state)
            assertTrue(v.select("z"))
            assertEquals("0", v.frame(220)!!.shown.still)
        }
    }

    @Test fun invalidOrIncompleteCatalogReturnsToDetail() {
        val broken = second.copy(stills = listOf(Still("wrong", a), Still("bad", b.copy(distance = Float.NaN))))
        val repeatedStill = second.copy(stills = List(2) { second.stills.first() })
        val blankId = State(" ", "T1", listOf(Still("2", b.copy(state = " "))))
        for (rows in listOf(
            emptyList(), listOf(first, first.copy(label = "T1")), listOf(first, broken),
            listOf(first, repeatedStill), listOf(first, blankId), listOf(first, second.copy(label = " ")),
        )) {
            val v = StateSwitch("p", rows, a, true)
            assertTrue(v.choices.isEmpty())
            assertNull(v.frame())
            assertFalse(v.select("z"))
            v.useStills()
            assertNull(v.frame())
        }
    }

    @Test fun staleAndInvalidHitsNeverSubmit() {
        val v = viewer()
        val old = v.frame()!!
        assertFalse(v.select("unknown"))
        assertFalse(v.scrub("a", Float.NaN))
        assertSame(old, v.frame())
        fun refused(frame: StateSwitch.Frame, x: Float, part: String?) {
            assertFalse(v.pick(frame, x, { part }) { _, _ -> fail() })
        }
        refused(old, Float.NaN, "h")
        refused(old, .3f, "")
        refused(old, .3f, null)
        v.useStills()
        refused(old, .3f, "h")
        val current = v.frame()!!
        assertFalse(v.pick(current, .3f, { v.close(); "h" }) { _, _ -> fail() })
        refused(current, .3f, "h")
        assertNull(v.frame())
        assertFalse(v.select("a"))
    }
}
