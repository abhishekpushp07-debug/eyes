package studio.apps.chat

import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.GuardedControls
import studio.apps.chat.composer.InputGuard
import studio.apps.chat.composer.OptionTray
import studio.apps.chat.composer.ReplyGate
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.SendActions
import studio.apps.chat.composer.SendFlow
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// All time values are virtual milliseconds and the tap storm uses a reproducible kernel seed.
@Suppress("MagicNumber")
class InputGuardTest {
    @Test
    fun doubleTapFlightResizeAndTimeoutShareOneVersion() {
        var version = 4L
        val guard = InputGuard { version }
        val token = guard.drawn()
        val controls = GuardedControls(guard, token)
        val sends = mutableListOf<Long>()
        val actions = SendActions({}, {}, {}, {}, sends::add)
        val flow = SendFlow(ComposerState.Ready("Sample"), actions) {}
        repeat(10) { controls.send(flow, it * 10L) }
        assertEquals(1, sends.size)
        assertFalse(guard.enabled(token, 399))
        assertTrue(guard.enabled(token, 400))
        assertFalse(controls.send(flow, 410))
        guard.invalidateControls()
        assertFalse(guard.press(token, 500) { error("resized") })
        val fresh = guard.drawn()
        version++
        assertFalse(guard.press(fresh, 501) { error("stale") })
        assertTrue(guard.enabled(guard.drawn(), 501))
    }

    @Test
    fun resizeDuringRejectionReleasesOnlyTheFailedPress() {
        val guard = InputGuard { 5 }
        val original = guard.drawn()
        val accepted =
            guard.pressIfAccepted(original, 25) {
                guard.invalidateControls()
                assertFalse(guard.enabled(guard.drawn(), 25))
                false
            }
        assertFalse(accepted)
        assertFalse(guard.enabled(original, 26))
        assertTrue(guard.press(guard.drawn(), 26) {})

        guard.invalidateControls()
        val replacement = guard.drawn()
        assertFalse(guard.enabled(replacement, 425))
        assertTrue(guard.enabled(replacement, 426))
    }

    @Test
    fun finishingTheLineLeavesTheVersionFreeForAnImmediateSend() {
        val guard = InputGuard { 3 }
        val token = guard.drawn()
        val controls = GuardedControls(guard, token)
        val events = mutableListOf<String>()
        val actions = SendActions({ events.add("finish") }, {}, {}, {}, { events.add("send") })
        val flow = SendFlow(ComposerState.Composing("Sample", 2), actions) {}

        assertTrue(controls.send(flow, 5))
        assertEquals(ComposerState.Ready("Sample"), flow.display.composer)
        assertEquals(listOf("finish"), events)
        assertTrue(guard.enabled(token, 5))
        assertTrue(controls.send(flow, 6))
        assertFalse(controls.send(flow, 7))
        assertFalse(guard.enabled(token, 405))
        assertTrue(guard.enabled(token, 406))
        assertEquals(listOf("finish", "send"), events)
    }

    @Test
    fun staleOrResizedControlsCannotFinishAndHeldFlightsKeepTheNextLineInert() {
        var version = 1L
        val guard = InputGuard { version }
        val stale = GuardedControls(guard, guard.drawn())
        val composing = ComposerState.Composing("Next", 1)
        var finishes = 0
        val flow = SendFlow(composing, SendActions({ finishes++ }, {}, {}, {}, {})) {}
        version++
        assertFalse(stale.send(flow, 0))
        val resized = GuardedControls(guard, guard.drawn())
        guard.invalidateControls()
        assertFalse(resized.send(flow, 1))
        assertEquals(composing, flow.display.composer)
        assertEquals(0, finishes)

        val current = GuardedControls(guard, guard.drawn())
        flow.update(ComposerState.Ready("First"))
        assertTrue(current.send(flow, 2))
        flow.accepted(1, 12, composing)
        version++
        val next = GuardedControls(guard, guard.drawn())
        assertFalse(next.send(flow, 3))
        assertEquals(0, finishes)
        flow.settle(222)
        assertTrue(next.send(flow, 223))
        assertEquals(1, finishes)
        assertEquals(ComposerState.Ready("Next"), flow.display.composer)
    }

    @Test
    fun twoFingersOnDifferentChoicesHaveOneWinner() {
        val guard = InputGuard { 1 }
        val controls = GuardedControls(guard, guard.drawn())
        val thread = ThreadId("here")
        val posted = mutableListOf<Int>()
        val tray =
            OptionTray.create(thread, ReplyGate(thread, true, true), {
                listOf(ReplyOption("A", "A"), ReplyOption("B", "B"))
            }, posted::add)
        val start = CountDownLatch(1)
        val workers = Executors.newFixedThreadPool(2)
        try {
            val presses =
                (0..1).map { index ->
                    workers.submit<Boolean> {
                        start.await()
                        controls.option(tray, index, 0)
                    }
                }
            start.countDown()
            assertEquals(1, presses.count { it.get(5, TimeUnit.SECONDS) })
            assertEquals(1, posted.size)
            assertEquals(posted.single(), tray.chosen?.index)
        } finally {
            workers.shutdownNow()
        }
        assertFalse(controls.option(tray, 0, 500))
    }

    @Test
    fun fiveHundredEventStormNeverPostsAStaleOrRepeatedVersion() {
        val fixture = ArtworkEpisode()
        val send = Op.Say(fixture.start.player, Body.Text("Continue"))
        val enter = Op.Enter(OpContext.InThread(fixture.thread))
        val ops = listOf(enter) + List(500) { send } + Op.Lock("Done", true)
        val pack = EpisodePack(fixture.pack.header, ops).withAssets(false, emptyList())
        var state = Vm.run(pack, fixture.start)
        var journal = Journal()
        val guard = InputGuard { journal.inputs.size.toLong() }
        var draw = guard.drawn()
        var random = Rng(82)
        var now = 0L
        var accepted = 0
        val trace = mutableListOf<Long>()
        repeat(500) {
            val (event, next) = random.nextInt(10)
            random = next
            now += event
            if (event == 0) guard.invalidateControls()
            if (event <= 2) draw = guard.drawn()
            val ok =
                guard.press(draw, now) {
                    assertEquals(journal.inputs.size.toLong(), it)
                    trace.add(it)
                    val before = state.world
                    state = checkNotNull(Vm.apply(pack, before, Input.Send).getOrNull())
                    journal = journal.append(Input.Send, before, state)
                }
            if (ok) accepted++
        }
        assertEquals(145, accepted)
        assertEquals(accepted, journal.inputs.size)
        assertEquals(accepted, trace.size)
        assertEquals(trace.size, trace.toSet().size)
        Logger.getLogger("InputGuard").info("taps=500 accepted=$accepted journal=${journal.inputs.size}")
    }
}
