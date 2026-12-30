package studio.app

import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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
import studio.render.scene3d.host.LightHandle
import studio.render.scene3d.host.ThermalGuard

/** Synthetic JVM rehearsal. The test host supplies navigation, touch coordinates and frame boundaries. */
@RunWith(Parameterized::class)
class ObjectsUiTest(private val question: Question, private val mode: Mode) {
    enum class Mode(
        val failedRead: (() -> Long?)? = null,
        val replacementStaging: Long? = null,
        val workerBytes: Long = 0,
        val vetoBytes: Long? = null,
    ) {
        LIVE, STILLS, FAULT, DELAYED_LOSS, REOPEN_LOSS, LAST_BYTE, DENIED, GROW_TO_LIMIT, GROW_OVER_LIMIT,
        MISSING({ null }), NEGATIVE({ -1L }), THROWING({ error("shared counter unavailable") }),
        OUT_OF_MEMORY({ throw OutOfMemoryError("shared counter") }),
        MID_EXACT(replacementStaging = 9), MID_DENIED(replacementStaging = 10),
        MID_BUSY_EXACT(replacementStaging = 9, workerBytes = 3),
        MID_BUSY_DENIED(replacementStaging = 9, workerBytes = 4),
        MID_BUSY_FAILED(replacementStaging = 9, workerBytes = 3),
        MID_BUSY_VETO_SLOT(replacementStaging = 9, workerBytes = 3, vetoBytes = 32),
        MID_BUSY_VETO_STAGING(replacementStaging = 9, workerBytes = 3, vetoBytes = 9),
    }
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
    private val flat = front.copy(state = "s1", yaw = 60f)
    private val kept = flat.copy(lightAzimuth = 90f, lightElevation = 8f)
    private val admitted = mode != Mode.STILLS && mode != Mode.DENIED
    private val mid = mode.replacementStaging != null
    private val replaced = mode == Mode.MID_EXACT || mode == Mode.MID_BUSY_EXACT
    // Charge both slots on Reference and just the replacement on Mid. Include overlapping staging.
    private var shared = when (mode) {
        Mode.LAST_BYTE, Mode.GROW_TO_LIMIT, Mode.GROW_OVER_LIMIT -> 109_999_999L - 72
        Mode.DENIED -> 110_000_000L - 72
        Mode.MID_EXACT, Mode.MID_DENIED -> 109_999_999L - 41
        Mode.MID_BUSY_EXACT, Mode.MID_BUSY_DENIED, Mode.MID_BUSY_FAILED,
        Mode.MID_BUSY_VETO_SLOT, Mode.MID_BUSY_VETO_STAGING -> 109_999_999L - 44
        else -> 0L
    }
    private val loads = mutableListOf<Side>()
    private val lowerQuotes = mutableListOf<Long>()
    private var readShared: () -> Long? = { shared }

    private fun layout(side: Side, asset: String): ObjectPair.Growth {
        assertEquals(if (side == Side.Upper) "a" else "b", asset)
        if (!mid || side != Side.Lower) return ObjectPair.Growth(32, 8)
        // The staging requirement changes only once the old slot has actually been released.
        val staging = if (slots.pixels(Side.Upper) != null) 8L else checkNotNull(mode.replacementStaging)
        lowerQuotes.add(staging)
        return ObjectPair.Growth(32, staging)
    }

    private fun load(side: Side, asset: String, data: ByteArray, tmp: ByteArray): Boolean {
        assertEquals(if (side == Side.Upper) "a" else "b", asset)
        assertEquals(32, data.size)
        assertEquals(if (mid && side == Side.Lower) 9 else 8, tmp.size)
        loads.add(side)
        if (mode.workerBytes > 0 && side == Side.Lower) {
            // The old slot is gone. Both arrays and the worker are still charged.
            assertEquals(3, pending.size)
            assertEquals(ObjectPair.Usage(shared, 0, 0, 44), slots.measure())
            assertFalse(slots.withSharedBytes(1) { fail("overlapping staging bytes reused") })
            data[0] = 1
            if (mode == Mode.MID_BUSY_FAILED) return false
        }
        return true
    }
    internal val requests = mutableListOf<Pair<Long, Long>>()

    private fun allowAllocation(bytes: Long, reserved: Long): Boolean {
        if (!mid) return true
        for (side in Side.entries) assertNull(slots.pixels(side))
        requests.add(bytes to reserved)
        return loads.isEmpty() || bytes != mode.vetoBytes
    }

    private fun viewer() = ObjectPair.BufferViewer({ readShared() }, ::layout, ::allowAllocation, ::load)
    private var slots = viewer()
    private var level = Level.NORMAL
    private val guard = ThermalGuard { level }
    private data class Tap(val side: Side, val x: Int)
    private val pending = ArrayDeque<Tap>()
    private val answers = mutableListOf<Pair<String, String>>()
    private lateinit var upper: StateSwitch
    private lateinit var pair: ObjectPair
    private lateinit var drawnLower: ObjectPair.Frame
    private lateinit var view: () -> Unit
    private var visit: Any? = null
    private lateinit var rendererLost: () -> Unit

    private fun item(id: String, pose: ViewPose) = ObjectPair.Item(
        id, 1.0, pose, listOf(
            ObjectPair.Still("$id-old", kept.copy(state = "s0")),
            ObjectPair.Still("$id-front", front.copy(state = "s1")),
            ObjectPair.Still("$id-flat", flat),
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
            // A posted renderer event belongs to its opening, even if the same pin is opened again.
            val ticket = Any()
            visit = ticket
            rendererLost = { if (visit === ticket) showNearestStill() }
            guard.open(this, true, 0, 0)
            return true
        }

        override fun stills(origin: Origin) = guard.open(this, false, 0, 0)
        override fun live(idleTurnAllowed: Boolean, scaleCeiling: Double, effectsAllowed: Boolean) =
            pair.frames(100.0).count { it.live } == if (mid) 1 else 2

        override fun showNearestStill() {
            pair.useStills()
            upper.useStills()
        }
        override fun releaseRenderer() = pair.useStills()
    }

    private val binder = ObjectPinCard({ it }, host)

    private fun closeVisit() {
        visit = null
        binder.dismissDetail()
        upper.close()
        guard.close()
        pair.close()
    }

    private fun strip() = KeptViews(1, mapOf("s0" to 1, "s1" to 2), "full")

    private fun savedViews(): ByteArray {
        val handle = checkNotNull(LightHandle.create(true, "Key", 0.0, 40.0) {})
        assertTrue(handle.press(true))
        handle.drag(0.04, 0.0)
        handle.release()
        val prior = strip()
        check(prior.keep(1, handle.key.pose(flat)) == null)
        check(prior.keep(1, front) == null)
        return prior.save(1)
    }

    private fun prepare() {
        val saved = savedViews()
        val previousLoads = loads.size
        val card = checkNotNull(binder.bind("a", listOf(
            ObjectPinCard.State("s0", listOf("a-start")),
            ObjectPinCard.State("s1", listOf("a-front", "a-flat", "a-side")),
        )))
        card.open()
        assertEquals(previousLoads, loads.size)
        val strip = strip()
        assertTrue(strip.load(1, saved))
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
        val tier = if (mid) ObjectPair.Tier.Mid else ObjectPair.Tier.Reference
        pair = ObjectPair(a, item("b", flat), tier, slots)
    }

    private fun open() {
        view()
        val bytes = if (admitted) 32L else 0L
        assertEquals(ObjectPair.Usage(shared, bytes, if (mid) 0L else bytes), slots.measure())
        val restored = pair.frames(100.0)
        assertEquals(listOf(kept, kept), restored.map { it.pose })
        if (restored.first().live) {
            val pose = restored.first().pose
            var changes = 0
            val handle = checkNotNull(LightHandle.create(
                true, "Key", pose.lightAzimuth.toDouble(), pose.lightElevation.toDouble(),
            ) { changes++ })
            assertTrue(handle.press(true))
            handle.drag(0.0, 0.0) // A centre drag keeps the restored azimuth.
            handle.release()
            assertEquals(1, changes)
            val changed = handle.key.pose(pose)
            pair.light(changed.lightAzimuth, changed.lightElevation)
        }
        pair.orbit(Side.Upper, -15f, 0f)
        assertTrue(upper.updatePose(pair.frames(100.0).first().pose))
        if (question == Question.STATE) {
            assertTrue(upper.select("s0"))
            assertEquals("s0", upper.frame(220)!!.shown.pose.state)
            assertTrue(upper.scrub("s1", 0.5f))
        }
    }

    private fun fault() {
        when (question) {
            Question.STATE, Question.PAIR -> rendererLost() // Loss and trim share this entry point.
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

    private fun dispatch(frame: StateSwitch.Frame, lower: ObjectPair.Frame, tap: Tap = pending.removeFirst()) {
        if (answers.isNotEmpty()) return
        fun submit(asset: String, id: String) {
            assertEquals(1, pending.size) // The first hit must succeed before its repeat.
            answers.add(asset to id)
        }
        when (tap.side) {
            Side.Upper -> upper.pick(frame, tap.x / 100f, {
                hit(frame.asset, it.pose, it.still, tap)
            }, ::submit)
            // StateSwitch already checks frame identity. ObjectPair picks its most recent draw.
            Side.Lower -> if (lower === drawnLower) pair.pick(tap.side, 100.0, {
                assertTrue(it === lower)
                hit(it.asset, it.pose, it.still, tap)
            }, ::submit)
        }
    }

    private fun drawAndDispatch() {
        val previous = checkNotNull(upper.frame())
        val previousLower = drawnLower
        val late = if (mode == Mode.DELAYED_LOSS) Tap(question.side, question.x - 1) else null
        if (late != null) {
            val pose = if (late.side == Side.Lower) previousLower.pose else (previous.incoming ?: previous.shown).pose
            assertNull(hit(question.answer.first, pose, null, late))
            rendererLost()
        }
        if (mid) {
            // Pick the displayed lower still first. Its miss requests a swap while three taps are queued.
            dispatch(previous, previousLower)
            assertTrue(answers.isEmpty())
            assertEquals(3, pending.size)
            assertEquals(ObjectPair.Usage(shared, 32, 0, mode.workerBytes), slots.measure())
        }
        val frames = pair.frames(100.0)
        drawnLower = frames.last()
        // A Mid swap can retire the upper slot while the lower one is still live.
        if (!frames.first().live) upper.useStills()
        val frame = checkNotNull(upper.frame())
        val upperLive = admitted && !mid && mode != Mode.FAULT &&
            mode != Mode.DELAYED_LOSS && mode != Mode.REOPEN_LOSS &&
            mode != Mode.GROW_OVER_LIMIT && mode.failedRead == null
        val lowerLive = upperLive || replaced
        assertEquals(listOf(upperLive, lowerLive), frames.map { it.live })
        assertEquals(upperLive, frame.shown.still == null)
        if (mid) assertEquals(listOf(8L, mode.replacementStaging), lowerQuotes)
        if (mode.failedRead == null) {
            val usage = ObjectPair.Usage(shared, if (upperLive) 32 else 0, if (lowerLive) 32 else 0, mode.workerBytes)
            assertEquals(usage, slots.measure())
        } else {
            // A missing total cannot prove release. Inspect both slots before the first pick.
            for (side in Side.entries) assertNull(slots.pixels(side))
        }
        if (!upperLive) assertEquals("a-side", frames.first().still)
        if (!lowerLive) assertEquals("b-side", frames.last().still)
        if (question == Question.STATE) {
            assertEquals(0.5f, frame.fraction, 0f)
            assertEquals("s0", frame.shown.pose.state)
            assertEquals("s1", frame.incoming!!.pose.state)
            if (!upperLive) {
                assertEquals("a-old", frame.shown.still)
                assertEquals("a-side", frame.incoming.still)
            }
        }
        if (late != null) {
            // A live miss lies inside the replacement region. Only a fresh tap may use it.
            assertTrue(previous !== frame && previousLower !== drawnLower)
            dispatch(previous, previousLower, late)
            assertTrue("retired tap reached the still", answers.isEmpty())
            assertEquals(1, pending.size)
            repeat(2) { pending.add(late.copy()) }
        }
        while (pending.isNotEmpty()) dispatch(frame, drawnLower)
    }

    private fun replay() {
        if (mode.workerBytes == 0L) return drawAndDispatch()
        val acquired = CountDownLatch(1)
        val release = CountDownLatch(1)
        val worker = CompletableFuture.supplyAsync {
            slots.withSharedBytes(mode.workerBytes) {
                acquired.countDown()
                assertTrue(release.await(5, TimeUnit.SECONDS))
            }
        }
        val retained = ObjectPair.Usage(shared, 0, if (replaced) 32 else 0)
        try {
            assertTrue(acquired.await(5, TimeUnit.SECONDS))
            drawAndDispatch()
            assertEquals(retained.copy(reserved = mode.workerBytes), slots.measure())
            if (!replaced) assertFalse(slots.withSharedBytes(1) { fail("retired rig accepted work") })
        } finally {
            release.countDown()
            assertTrue(worker.get(5, TimeUnit.SECONDS))
        }
        assertEquals(retained, slots.measure())
    }

    private fun queueTaps(lower: ObjectPair.Frame) {
        drawnLower = lower
        if (mid) {
            assertEquals("b-side", lower.still)
            pending.add(Tap(Side.Lower, 0))
        }
        // At the divider, x=50 must miss on the old layer even though it hits h2 on the new one.
        pending.add(Tap(question.side, if (question == Question.STATE) 50 else 0))
        if (mode != Mode.DELAYED_LOSS) repeat(2) { pending.add(Tap(question.side, question.x)) }
        when (mode) {
            Mode.FAULT -> fault()
            Mode.GROW_TO_LIMIT, Mode.GROW_OVER_LIMIT -> {
                // The 8-byte staging buffer has gone. Only the two retained slots still count.
                shared += if (mode == Mode.GROW_TO_LIMIT) 8L else 9L
                assertEquals(ObjectPair.Usage(shared, 32, 32), slots.measure())
            }
            else -> mode.failedRead?.let { failure ->
                assertEquals(ObjectPair.Usage(shared, 32, 32), slots.measure())
                readShared = failure
            }
        }
        assertTrue(answers.isEmpty())
    }

    @Test fun queuedTapSurvivesTheNextSafeFrame() {
        val baseline = checkNotNull(slots.measure())
        val retiredLoss = if (mode == Mode.REOPEN_LOSS) {
            prepare()
            val posted = try {
                open()
                rendererLost
            } finally {
                closeVisit()
            }
            assertEquals(baseline, slots.measure())
            assertTrue(slots.retired)
            slots = viewer()
            posted
        } else null
        prepare()
        try {
            open()
            val before = pair.frames(100.0)
            assertEquals(listOf(admitted, admitted && !mid), before.map { it.live })
            val turned = kept.copy(yaw = 45f, lightElevation = if (admitted) 5f else 8f)
            assertEquals(listOf(turned, turned), before.map { it.pose })
            if (!admitted) assertEquals(baseline, slots.measure())
            queueTaps(before.last())
            if (retiredLoss != null) {
                val wipe = checkNotNull(upper.frame())
                val taps = pending.toList()
                retiredLoss()
                assertEquals("old renderer retired the reopened pair", ObjectPair.Usage(0, 32, 32), slots.measure())
                assertTrue(wipe === upper.frame())
                assertTrue(answers.isEmpty())
                assertEquals(taps, pending.toList())
                rendererLost()
            }
            replay()
            assertEquals(listOf(question.answer), answers)
            assertTrue(pending.isEmpty())
            shared = baseline.shared
            readShared = { shared }
            val recovered = pair.frames(100.0)
            assertEquals(before.map { it.pose }, recovered.map { it.pose })
            upper.release(commit = true)
            assertEquals("s1", upper.frame()!!.shown.pose.state)
            if (mode == Mode.GROW_OVER_LIMIT || (mid && !replaced) || mode.failedRead != null) {
                assertEquals(listOf("a-side", "b-side"), recovered.map { it.still })
                assertEquals("a-side", upper.frame()!!.shown.still)
                assertEquals(baseline, slots.measure())
            }
        } finally {
            closeVisit()
        }
        assertTrue(pair.frames(100.0).isEmpty())
        assertEquals(when (mode) {
            Mode.STILLS -> emptyList()
            Mode.REOPEN_LOSS -> Side.entries + Side.entries
            Mode.DENIED, Mode.MID_DENIED, Mode.MID_BUSY_DENIED,
            Mode.MID_BUSY_VETO_SLOT, Mode.MID_BUSY_VETO_STAGING -> listOf(Side.Upper)
            else -> Side.entries
        }, loads)
        assertEquals(baseline, slots.measure())
    }
}
