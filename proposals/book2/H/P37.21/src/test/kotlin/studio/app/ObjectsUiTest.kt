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
import studio.apps.evidence.`object`.ObjectPair.Side
import studio.apps.evidence.`object`.StateSwitch
import studio.platform.device.ThermalSignal.Level
import studio.render.scene3d.api.ViewPose
import studio.render.scene3d.host.ThermalGuard

/** Synthetic JVM rehearsal. The test host supplies navigation, touch coordinates and frame boundaries. */
@RunWith(Parameterized::class)
class ObjectsUiTest(private val question: Question, private val mode: Mode) {
    enum class Mode { LIVE, STILLS, FAULT, DENIED }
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
    // A second 32-byte slot plus 8 bytes of staging reaches the excluded 110 MB boundary.
    private val shared = if (mode == Mode.DENIED) 110_000_000L - 72 else 0L
    private val slots = ObjectPair.BufferViewer({ shared }, { _, _ -> ObjectPair.Growth(32, 8) }) { _, _, _, _ ->
        loads++
        true
    }
    private var loads = 0
    private var level = Level.NORMAL
    private val guard = ThermalGuard { level }
    private data class Tap(val side: Side, val x: Int)
    private val pending = ArrayDeque<Tap>()
    private val answers = mutableListOf<Pair<String, String>>()
    private lateinit var upper: StateSwitch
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

        override fun showNearestStill() {
            pair.useStills()
            upper.useStills()
        }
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
        val a = item("a", pose)
        val states = a.stills.groupBy { it.pose.state!! }.map { (id, stills) ->
            StateSwitch.State(id, id, stills.map { StateSwitch.Still(it.id, it.pose) })
        }
        upper = StateSwitch(a.asset, states, pose, mode != Mode.STILLS)
        pair = ObjectPair(a, item("b", pose), ObjectPair.Tier.Reference, slots)
        view()
        pair.orbit(Side.Upper, -15f, 0f)
        pair.light(30f, 6f)
        assertTrue(upper.updatePose(pair.frames(100.0).first().pose))
        if (question == Question.STATE) {
            assertTrue(upper.select("s0"))
            assertEquals("s0", upper.frame(220)!!.shown.pose.state)
            assertTrue(upper.scrub("s1", 0.5f))
        }
    }

    private fun fault() {
        when (question) {
            Question.STATE, Question.PAIR -> host.showNearestStill() // Loss and trim share this entry point.
            Question.LIGHT -> {
                level = Level.THROTTLED
                guard.update(16, 0, gestureActive = true)
                assertEquals(ObjectPair.Usage(0, 32, 32), slots.measure())
                level = Level.NORMAL
                guard.update(17, 0, gestureActive = false)
            }
        }
    }

    private fun hit(asset: String, pose: ViewPose, still: String?, tap: Tap): String? {
        if (still != null) return when {
            still == "a-side" && tap.x in 16..24 -> "h1"
            still == "a-side" && tap.x in 46..54 -> "h2"
            still == "b-side" && tap.x in 76..84 -> "h3"
            else -> null
        }
        check(slots.pixels(tap.side) != null)
        return when {
            asset == "a" && pose.state == "s1" && tap.x == 20 -> "h1"
            asset == "a" && pose.state == "s1" && pose.lightElevation < 10f && tap.x == 50 -> "h2"
            asset == "b" && pose.yaw == 45f && tap.x == 80 -> "h3"
            else -> null
        }
    }

    private fun drawAndDispatch() {
        val frames = pair.frames(100.0)
        val frame = checkNotNull(upper.frame())
        val live = mode == Mode.LIVE
        assertEquals(List(2) { live }, frames.map { it.live })
        assertEquals(live, frame.shown.still == null)
        if (!live) {
            assertEquals(listOf("a-side", "b-side"), frames.map { it.still })
            assertEquals(ObjectPair.Usage(shared, 0, 0), slots.measure())
        }
        if (question == Question.STATE) {
            assertEquals(0.5f, frame.fraction, 0f)
            assertEquals("s0", frame.shown.pose.state)
            assertEquals("s1", frame.incoming!!.pose.state)
            if (!live) {
                assertEquals("a-old", frame.shown.still)
                assertEquals("a-side", frame.incoming.still)
            }
        }
        fun submit(asset: String, id: String) {
            answers.add(asset to id)
        }
        while (pending.isNotEmpty()) {
            val tap = pending.removeFirst()
            if (answers.isNotEmpty()) continue
            when (tap.side) {
                Side.Upper -> upper.pick(frame, tap.x / 100f, {
                    hit(frame.asset, it.pose, it.still, tap)
                }, ::submit)
                Side.Lower -> pair.pick(tap.side, 100.0, {
                    hit(it.asset, it.pose, it.still, tap)
                }, ::submit)
            }
        }
    }

    @Test fun queuedTapSurvivesTheNextSafeFrame() {
        val baseline = slots.measure()
        open()
        try {
            val before = pair.frames(100.0)
            val admitted = mode == Mode.LIVE || mode == Mode.FAULT
            assertEquals(List(2) { admitted }, before.map { it.live })
            val turned = kept.copy(yaw = 45f, lightAzimuth = 30f, lightElevation = 6f)
            assertEquals(listOf(turned, turned), before.map { it.pose })
            if (!admitted) assertEquals(baseline, slots.measure())
            // At the divider, x=50 must miss on the old layer even though it hits h2 on the new one.
            pending.add(Tap(question.side, if (question == Question.STATE) 50 else 0))
            repeat(2) { pending.add(Tap(question.side, question.x)) }
            if (mode == Mode.FAULT) fault()
            assertTrue(answers.isEmpty())
            drawAndDispatch()
            assertEquals(listOf(question.answer), answers)
            assertTrue(pending.isEmpty())
            assertEquals(before.map { it.pose }, pair.frames(100.0).map { it.pose })
            upper.release(commit = true)
            assertEquals("s1", upper.frame()!!.shown.pose.state)
        } finally {
            upper.close()
            guard.close()
            pair.close()
        }
        assertTrue(pair.frames(100.0).isEmpty())
        assertEquals(when (mode) {
            Mode.STILLS -> 0
            Mode.DENIED -> 1
            else -> 2
        }, loads)
        assertEquals(baseline, slots.measure())
    }
}
