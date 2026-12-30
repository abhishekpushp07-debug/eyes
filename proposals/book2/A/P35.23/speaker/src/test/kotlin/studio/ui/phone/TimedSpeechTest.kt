package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.apps.stream.StreamA11y.PoliteQueue
import studio.apps.stream.StreamVisit
import studio.engine.director.RealtimeRun
import studio.engine.director.StoryInstant
import studio.engine.session.StreamSelector
import studio.engine.session.StreamSource
import studio.script.model.AppId
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.Open
import studio.ui.phone.lock.AccessibleTimedReturn
import studio.ui.phone.lock.MemoryA11y.Action
import studio.ui.phone.lock.MemoryA11y.Button
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MidEpisodeReturn.*

class TimedSpeechTest {
    private val labels = Labels("phone", "question", "page", "call", "resume", "continue")
    private val queue = PoliteQueue()
    private val run = RealtimeRun(60_000, StoryInstant(4), emptyList())
    private val stream = StreamDef("s", AppId("a"), listOf(StreamCue(0, Open)))
    private val visit = StreamVisit(StreamSelector(stream) { StreamSource(listOf("N"), "T", "A") }, run)
    private val first = checkNotNull(visit.attach(0))
    private val fuse = run {
        check(first.open(0, 7, 10))
        checkNotNull(first.fuse(9, 7)).also { check(visit.pause(first, 9)) }
    }
    private val paused = run.checkpoint()
    private val saved = Saved(windows = Windows(fuse.prompt.remainingMs, paused.span.remainingMs))
    private var now = 259_200_009L
    private var samples = 0

    private fun warning(): AccessibleTimedReturn<RealtimeRun.Host> {
        val view = AccessibleTimedReturn(saved, labels, { error("no heading") }) {
            samples++
            visit.attach(now)
        }
        val intro = checkNotNull(view.takeSpeech())
        assertEquals(listOf(labels.phone), intro.parts)
        check(view.finish(intro, true) && view.perform(checkNotNull(view.button)))
        assertTrue(view.screen is ResumeNotice)
        return view
    }

    // Bind one exact phone reading to one output request. The queue grant belongs to the player press.
    private inner class Reading(
        output: PoliteQueue,
        val view: AccessibleTimedReturn<RealtimeRun.Host>,
        start: Reading.() -> Boolean = { true },
    ) {
        private val speech = checkNotNull(view.takeSpeech())
        private var accepted = false
        private var outcome: Boolean? = null
        private var silent = false
        var ticket: PoliteQueue.Ticket? = null
            private set
        val surface = output.attachChecked { words, issued ->
            assertEquals(labels.resume, words)
            assertNull(ticket)
            ticket = issued
            accepted = start()
            if (accepted) report() else view.finish(speech, false)
            accepted
        }
        private val grant = surface.warning(speech.parts.single())

        private fun report() {
            if (accepted && silent) outcome?.let { view.finish(speech, it) }
        }

        fun end(completed: Boolean) {
            val issued = checkNotNull(ticket)
            if (completed) issued.finished() else issued.terminal()
            if (outcome != null) return
            outcome = completed
            report()
        }

        fun drain() {
            checkNotNull(ticket).drained()
            if (silent) return
            silent = true
            report()
        }

        fun press(shown: Button) = view.button === shown && grant() && view.perform(shown)
    }

    @Test fun refusedStartReleasesOnlyItsOwnReading() {
        lateinit var prefix: PoliteQueue.Ticket
        queue.attach { _, issued -> prefix = issued }
        queue("prefix")
        val phone = warning()
        val denied = Reading(queue, phone) { false }
        prefix.finished()
        assertNull(denied.ticket)
        prefix.drained()
        assertNotNull(denied.ticket)
        assertNull(phone.button)
        val retry = Reading(queue, phone) {
            denied.end(true)
            denied.drain()
            assertNull(view.button)
            end(true)
            drain()
            assertNull("Inline callbacks exposed Continue before acceptance", view.button)
            true
        }
        assertNotSame(denied.ticket, retry.ticket)
        assertFalse(denied.press(checkNotNull(phone.button)))
        play(retry)
    }

    @Test fun interruptedWarningCannotAuthorizeItsOwnRetry() {
        val cut = Reading(queue, warning())
        cut.end(false)
        cut.end(true)
        assertNull(cut.view.button)
        assertNull("Uncertain start released the reading before silence", cut.view.takeSpeech())
        cut.drain()
        assertNull("Interrupted warning exposed Continue", cut.view.button)
        val retry = Reading(queue, cut.view)
        cut.end(true)
        cut.drain()
        assertNull(retry.view.button)
        retry.drain()
        assertNull(retry.view.button)
        retry.end(true)
        play(retry)
    }

    @Test fun departingSpeakerCannotAuthorizeAnIdenticalReplacement() {
        val old = Reading(queue, warning())
        val next = checkNotNull(queue.nextVisit())
        assertEquals(saved, old.view.cancel())
        val current = Reading(next, warning())
        old.drain()
        assertNull(current.ticket)
        old.end(true)
        assertNotNull(current.ticket)
        assertNull(old.view.button)
        assertNull(current.view.button)
        current.end(true)
        assertNull(current.view.button)
        current.drain()
        play(current)
    }

    @Test fun withdrawalBetweenCompletionAndPressRevokesTheDisplayedButton() {
        val old = Reading(queue, warning())
        old.end(true)
        old.drain()
        val retained = checkNotNull(old.view.button)
        old.surface.pause()
        assertSame(retained, old.view.button)
        assertFalse("Withdrawn surface restarted the clock", old.press(retained))
        assertEquals(saved, old.view.cancel())
        val current = Reading(queue, warning())
        current.end(true)
        current.drain()
        assertFalse(current.press(retained))
        play(current)
    }

    private fun play(reading: Reading) {
        val press = checkNotNull(reading.view.button)
        assertEquals(Action.Continue, press.action)
        assertFalse(reading.press(Button(press.action, press.label)))
        now += 60_000
        assertFalse(first.tick(now))
        assertNull(reading.view.host)
        assertSame(paused, run.checkpoint())
        assertEquals(0, samples)
        assertTrue(reading.press(press))
        assertFalse(reading.press(press))
        assertEquals(1, samples)
        val host = checkNotNull(reading.view.host)
        assertNull(visit.attach(now))
        assertEquals(fuse, host.fuse(now, 7))
        assertEquals(1L, fuse.prompt.remainingMs)
        assertFalse(host.choose(now + 1, 7))
        assertEquals(RealtimeRun.Decision(7, 10, null), visit.takeDecision(host, 7))
        assertNull(visit.takeDecision(host, 7))
    }
}
