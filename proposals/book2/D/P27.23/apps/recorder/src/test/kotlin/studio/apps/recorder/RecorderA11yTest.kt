package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.RecorderA11y.*
import studio.apps.recorder.live.*
import studio.apps.recorder.live.StopControl.Hand
import studio.engine.director.*
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile

class RecorderA11yTest {
    private val thread = ThreadId("take")
    private val peer = ContactId("peer")
    private val state = RecorderState.Live(thread, "Room", 0, null)
    private val line = RecordingRow(0, peer, "round", false)
    private val heard = mutableListOf<Announcement>()
    private var frame: LiveRecording.Frame? = null
    private var stops = 0
    private var now = 0L
    private var samples = 0
    private val live = LiveRecording(thread, { frame }) { stops++ }
    private val names = { id: ContactId? -> if (id == null) "Me" else "Guide" }
    private val reader = RecorderA11y(live, names, "Stop", { samples++; now }, heard::add)

    @Test fun fourLinesAndOneNoticeThroughButtonsOnly() {
        val selector = RecorderSelector()
        val take = assertNotNull(selector.start(thread, "Room"))
        val route = LiveRecording(thread, { frame }) {
            assertTrue(selector.stop(take))
            frame = null
        }
        val a11y = RecorderA11y(route, names, "Stop", { now }, heard::add)
        var choice: SpokenChoice? = null
        var seq = 0L
        lateinit var speech: SpeechReveal
        lateinit var panel: Panel
        speech = SpeechReveal(thread, PacingMath(), Pace.NORMAL) { at, event ->
            when (event) {
                is SpeechReveal.Speaking -> assertTrue(selector.speaking(take, event.contact))
                is SpeechReveal.ForeignNotice -> assertTrue(selector.notice(take, ++seq, event.context, event.offsetMs))
                is SpeechReveal.Revealed -> assertTrue(selector.reveal(take, ++seq, event.row))
            }
            if (seq == 1L && event is SpeechReveal.Revealed) {
                val options = listOf(SpokenChoice.Option("a", "red"), SpokenChoice.Option("b", "blue"))
                choice = SpokenChoice(route, options, { choice }) { _, picked ->
                    choice = null
                    speech.enqueue(SpeechReveal.Line(ContactId("self"), picked.words, SpeechProfile(), 1200, true))
                    speech.enqueue(SpeechReveal.ForeignNotice(ThreadId("other"), 1200))
                    repeat(2) { speech.enqueue(SpeechReveal.Line(peer, "round", SpeechProfile(), 1500)) }
                    speech.tap()
                }
            }
            val hand = if (seq == 5L) Hand.AWAITING_RECORDER_STOP else Hand.INERT
            val current = selector.recorder as RecorderState.Live
            val duration = (event as? SpeechReveal.Speaking)?.durationMs ?: 0L
            frame = route.Frame(current, selector.recordingRows(thread), hand, at, current.elapsedMs + duration, duration)
            panel = assertNotNull(a11y.present(choice))
        }
        speech.enqueue(SpeechReveal.Line(peer, "red blue", SpeechProfile(), 800))
        now = 400
        speech.advanceTo(now)
        assertTrue(heard.isEmpty())
        assertNull(panel.stop)
        assertEquals(400L, panel.readTimeMs())
        speech.advanceTo(800)
        assertEquals(listOf("red", "blue"), panel.options.map { it.label })
        val second = panel.options[1]
        assertTrue(second.click())
        assertFalse(second.click())
        speech.advanceTo(2999)
        assertNull(panel.stop)
        assertEquals(3, heard.size)
        speech.advanceTo(3000)
        assertEquals(listOf(PoliteLine("Guide", "red blue"), PoliteLine("Me", "blue"),
            PoliteLine("Guide", "round"), PoliteLine("Guide", "round"), StopAvailable), heard)
        val stop = assertNotNull(panel.stop)
        assertEquals("Stop", stop.label)
        assertTrue(stop.click())
        assertFalse(stop.click())
        assertNull(a11y.present())
        assertEquals(RecorderState.Idle, selector.recorder)
    }

    @Test fun ticksAreSilentAndReadTimeRequiresTheSameVisit() {
        frame = live.Frame(state.copy(speaking = peer), emptyList(), Hand.INERT, 0, 6000, 1000)
        val panel = assertNotNull(reader.present())
        for (tick in 0..500) {
            now = tick.toLong()
            assertNotNull(reader.present())
        }
        assertEquals(0, samples)
        assertEquals(3000L, panel.readTimeMs())
        frame = null
        assertNull(panel.readTimeMs())
        assertEquals(1, samples)
        assertTrue(heard.isEmpty())
    }

    @Test fun nudgeAndReturnCannotRepeatStopOrReviveAnEarlyAction() {
        frame = live.Frame(state, listOf(line), Hand.AWAITING_RECORDER_STOP, 0)
        val first = assertNotNull(reader.present()?.stop)
        frame = live.Frame(state, listOf(line), Hand.BLOCKED, 0)
        assertNull(reader.present())
        frame = live.Frame(state, listOf(line.copy()), Hand.NUDGED_RECORDER_STOP, 0)
        val current = assertNotNull(reader.present()?.stop)
        assertFalse(first.click())
        assertTrue(current.click())
        assertNull(reader.present()?.stop)
        assertEquals(1, stops)
        assertEquals(listOf(PoliteLine("Guide", "round"), StopAvailable), heard)
    }

    @Test fun foreignFramesAndReplacedOrTruncatedHistoryStaySilent() {
        frame = live.Frame(state, listOf(line), Hand.INERT, 0)
        assertNotNull(reader.present())
        val other = LiveRecording(thread, { frame }) { error("wrong take") }
        frame = other.Frame(state, listOf(line, line), Hand.AWAITING_RECORDER_STOP, 0)
        assertNull(reader.present())
        frame = live.Frame(state, emptyList(), Hand.AWAITING_RECORDER_STOP, 0)
        assertNull(reader.present())
        frame = live.Frame(state, listOf(line.copy(text = "square"), line), Hand.AWAITING_RECORDER_STOP, 0)
        assertNull(reader.present())
        assertEquals(1, heard.size)
        assertEquals(0, stops)
    }

    @Test fun stalePromptAndRetryWithEqualWordsKeepTheOriginalIndex() {
        frame = live.Frame(state, emptyList(), Hand.INERT, 0)
        var current: SpokenChoice? = null
        val chosen = mutableListOf<String>()
        fun offer() = SpokenChoice(live, listOf(SpokenChoice.Option("x", "one"), SpokenChoice.Option("y", "one")),
            { current }) { _, picked -> chosen.add(picked.id) }
        current = offer()
        val first = assertNotNull(reader.present(current))
        val stale = first.options.last()
        current = offer()
        assertFalse(stale.click())
        assertTrue(first.options.isEmpty())
        val retry = assertNotNull(reader.present(current))
        assertTrue(retry.options.last().click())
        assertTrue(retry.options.isEmpty())
        assertEquals(listOf("y"), chosen)
    }

    @Test fun interruptedDeliveryCannotReplayOrExposeTheNextLineWithoutFocus() {
        frame = live.Frame(state, listOf(line, line.copy(text = "square")), Hand.AWAITING_RECORDER_STOP, 0)
        val original = assertNotNull(frame)
        lateinit var guarded: RecorderA11y
        guarded = RecorderA11y(live, names, "Stop", { 0L }) { event ->
            heard.add(event)
            assertNull(guarded.present())
            if (heard.size == 1) {
                frame = null
                error("lost delivery result")
            }
        }
        assertFailsWith<IllegalStateException> { guarded.present() }
        assertNull(guarded.present())
        assertEquals(1, heard.size)
        frame = live.Frame(state, original.rows, Hand.AWAITING_RECORDER_STOP, 0)
        assertNotNull(guarded.present()?.stop)
        assertEquals(listOf(PoliteLine("Guide", "round"), PoliteLine("Guide", "square"), StopAvailable), heard)
    }
}
