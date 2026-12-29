package studio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.apps.evidence.card.ObjectPinCard
import studio.apps.evidence.card.ObjectPinCard.Origin
import studio.apps.evidence.`object`.KeptViews
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.Frame
import studio.apps.evidence.`object`.ObjectPair.Side
import studio.platform.device.ThermalSignal.Level
import studio.render.scene3d.api.ViewPose
import studio.render.scene3d.host.ThermalGuard

/** Synthetic JVM rehearsal. The test host supplies navigation, touch coordinates and frame boundaries. */
@RunWith(Parameterized::class)
class ObjectsUiTest(private val question: Question, private val mode: Mode) {
    enum class Mode { LIVE, STILLS, FAULT }
    enum class Question(internal val side: Side, val x: Int, val answer: Pair<String, String>) {
        STATE(Side.Upper, 20, "a" to "h1"),
        LIGHT(Side.Upper, 50, "a" to "h2"),
        PAIR(Side.Lower, 80, "b" to "h3"),
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} / {1}")
        fun cases() = Question.entries.flatMap { q -> Mode.entries.map { arrayOf(q, it) } }
    }

    private val front = ViewPose(0f, 0f, 1f, "s0", 0f, 40f)
    private val kept = front.copy(state = "s1", yaw = 60f, lightAzimuth = 20f, lightElevation = 5f)
    private val slots = ObjectPair.BufferViewer({ 0L }, { _, _ -> ObjectPair.Growth(32, 8) }) { _, _, _, _ ->
        loads++
        true
    }
    private var loads = 0
    private var level = Level.NORMAL
    private val guard = ThermalGuard { level }
    private lateinit var pair: ObjectPair
    private lateinit var view: () -> Unit

    private fun item(id: String, pose: ViewPose) = ObjectPair.Item(
        id, 1.0, pose, listOf(
            ObjectPair.Still("$id-old", kept.copy(state = "s0")),
            ObjectPair.Still("$id-front", front.copy(state = "s1")),
            ObjectPair.Still("$id-side", kept),
        ), 32L,
    )

    private val host = object : ObjectPinCard.Host, ThermalGuard.Host {
        override val canTurn = mode != Mode.STILLS
        override fun detail(origin: Origin, view: () -> Unit) {
            assertEquals(Origin("a", "s0", "a-start"), origin)
            this@ObjectsUiTest.view = view
        }

        override fun tryViewer(origin: Origin): Boolean {
            guard.open(this, true, 0, 0)
            return true
        }

        override fun stills(origin: Origin) = guard.open(this, false, 0, 0)
        override fun live(idleTurnAllowed: Boolean, scaleCeiling: Double, effectsAllowed: Boolean) =
            pair.frames(100.0).all { it.live }

        override fun showNearestStill() = pair.useStills()
        override fun releaseRenderer() = pair.useStills()
    }

    private fun open() {
        val card = checkNotNull(ObjectPinCard({ it }, host).bind("a", listOf(
            ObjectPinCard.State("s0", listOf("a-start")),
            ObjectPinCard.State("s1", listOf("a-front", "a-side")),
        )))
        card.open()
        assertEquals(0, loads)
        val strip = KeptViews(1, mapOf("s0" to 1, "s1" to 2), "full")
        check(strip.keep(1, kept) == null)
        check(strip.keep(1, front) == null)
        var pose = front
        if (mode == Mode.STILLS) {
            val stills = item("a", front).stills.map { KeptViews.Still(it.id, it.pose) }
            assertTrue(strip.restoreStill(1, 0, stills) { pose = it.pose })
        } else {
            assertTrue(strip.restore(1, 0) { pose = it })
        }
        assertEquals(kept, pose)
        pair = ObjectPair(item("a", pose), item("b", pose), ObjectPair.Tier.Reference, slots)
        view()
        pair.orbit(Side.Upper, -15f, 0f)
        pair.light(30f, 6f)
    }

    private fun fault() {
        when (question) {
            Question.STATE, Question.PAIR -> pair.useStills() // Loss and trim share this entry point.
            Question.LIGHT -> {
                level = Level.THROTTLED
                guard.update(16, 0, gestureActive = true)
                assertEquals(ObjectPair.Usage(0, 32, 32), slots.measure())
                level = Level.NORMAL
                guard.update(17, 0, gestureActive = false)
            }
        }
    }

    private fun hit(frame: Frame, x: Int): String? = if (frame.live) {
        check(slots.pixels(question.side) != null)
        when {
            frame.asset == "a" && frame.pose.state == "s1" && x == 20 -> "h1"
            frame.asset == "a" && frame.pose.lightElevation < 10f && x == 50 -> "h2"
            frame.asset == "b" && frame.pose.yaw == 45f && x == 80 -> "h3"
            else -> null
        }
    } else {
        when {
            frame.still == "a-side" && x in 16..24 -> "h1"
            frame.still == "a-side" && x in 46..54 -> "h2"
            frame.still == "b-side" && x in 76..84 -> "h3"
            else -> null
        }
    }

    @Test fun queuedTapSurvivesTheNextSafeFrame() {
        val baseline = slots.measure()
        val answers = mutableListOf<Pair<String, String>>()
        open()
        try {
            val before = pair.frames(100.0)
            assertEquals(List(2) { mode != Mode.STILLS }, before.map { it.live })
            val turned = kept.copy(yaw = 45f, lightAzimuth = 30f, lightElevation = 6f)
            assertEquals(listOf(turned, turned), before.map { it.pose })
            val pending = listOf(0, question.x)
            if (mode == Mode.FAULT) fault()
            val next = pair.frames(100.0)
            assertEquals(before.map { it.pose }, next.map { it.pose })
            assertEquals(List(2) { mode == Mode.LIVE }, next.map { it.live })
            if (mode != Mode.LIVE) {
                assertEquals(listOf("a-side", "b-side"), next.map { it.still })
                assertEquals(baseline, slots.measure())
            }
            for (x in pending) {
                assertTrue(answers.isEmpty())
                pair.pick(question.side, 100.0, { hit(it, x) }) { asset, id -> answers.add(asset to id) }
            }
            assertEquals(listOf(question.answer), answers)
        } finally {
            guard.close()
            pair.close()
        }
        assertTrue(pair.frames(100.0).isEmpty())
        assertEquals(if (mode == Mode.STILLS) 0 else 2, loads)
        assertEquals(baseline, slots.measure())
    }
}
