package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.RealtimeRun
import studio.engine.director.StoryInstant
import studio.ui.phone.lock.AccessibleTimedReturn
import studio.ui.phone.lock.MemoryA11y.Action
import studio.ui.phone.lock.MemoryA11y.Button
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MemoryA11y.Speech
import studio.ui.phone.lock.MidEpisodeReturn.*

class AccessibleTimedReturnTest {
    private val labels = Labels("phone", "question", "page", "call", "resume", "continue")
    private val timed = Saved(windows = Windows(deadlineMs = 1))
    private val title = "  Ω  "

    private fun AccessibleTimedReturn<*>.read(vararg parts: String): Button {
        val speech = checkNotNull(takeSpeech())
        assertEquals(parts.toList(), speech.parts)
        assertNull(takeSpeech())
        assertNull(button)
        assertTrue(finish(speech, true))
        assertFalse(finish(speech, true))
        assertNull(takeSpeech())
        return checkNotNull(button).also {
            assertEquals(Action.Continue, it.action)
            assertEquals(labels.proceed, it.label)
        }
    }

    @Test fun onlyFinalPressAttachesThePausedDirectorWithItsExactPrompt() {
        val run = RealtimeRun(60_000, StoryInstant(1), emptyList())
        val old = checkNotNull(run.restore(run.checkpoint(), 0))
        check(old.open(0, 4, 10) && old.change(8, RealtimeRun.Rate.Extended))
        val before = checkNotNull(old.fuse(9, 4))
        assertEquals(10L, before.remainingUnits)
        val pause = checkNotNull(old.pause(9))
        val saved = Saved(
            question = Question(listOf(8), listOf(null, 4)),
            page = Page(listOf(2, null), listOf(null, 5)),
            scene = Scene(3, 2, 1),
            windows = Windows(before.prompt.remainingMs, pause.span.remainingMs),
        )
        var now = 259_200_009L
        var samples = 0
        val view = AccessibleTimedReturn(saved, labels, { check(it == 3); title }) {
            samples++
            run.restore(pause, now)
        }
        assertTrue(view.perform(view.read(labels.question, labels.page, title)))
        assertTrue(view.screen is ResumeNotice)
        val warning = view.read(labels.resume)
        assertTrue(view.perform(warning))
        assertTrue(view.screen is Heading)
        val final = view.read(title)
        now += 60_000
        assertFalse(view.perform(warning))
        assertNull(view.revealNext())
        assertNull(view.host)
        assertSame(pause, run.checkpoint())
        assertEquals(0, samples)
        assertTrue(view.perform(final))
        assertFalse(view.perform(final))
        assertEquals(1, samples)
        assertNull(view.cancel())
        assertNull(view.takeSpeech())
        assertEquals(saved.question, (view.screen as Playing).question)
        assertEquals(saved.page, (view.screen as Playing).page)
        assertEquals(1, view.revealNext())
        assertNull(view.revealNext())
        val host = checkNotNull(view.host)
        assertEquals(before, host.fuse(now, 4))
        assertEquals(1L, host.prompt(now + 4, 4)?.remainingMs)
        assertFalse(host.choose(now + 5, 4))
        assertEquals(listOf(RealtimeRun.Decision(4, 14, null)), run.journal())
    }

    @Test fun cancellationRetiresSpeechAndButtonsAcrossAllThreeScreens() {
        val saved = timed.copy(scene = Scene(7, 1, 0))
        fun visit() = AccessibleTimedReturn(saved, labels, { title }) { error("early attach") }
        for (step in 0..2) for (done in listOf(false, true)) {
            val old = visit()
            val next = visit()
            for (view in listOf(old, next)) repeat(step) {
                assertTrue(view.perform(view.read(if (it == 0) title else labels.resume)))
            }
            val stale = checkNotNull(old.takeSpeech())
            if (done) assertTrue(old.finish(stale, true))
            val button = old.button
            assertEquals(saved, old.cancel())
            assertNull(old.cancel())
            assertSame(Closed, old.screen)
            assertNull(old.takeSpeech())
            assertNull(old.button)
            val live = checkNotNull(next.takeSpeech())
            assertEquals(stale.parts, live.parts)
            assertFalse(old.finish(stale, true))
            assertFalse(next.finish(stale, true))
            assertFalse(next.finish(Speech(live.parts), true))
            assertTrue(next.finish(live, true))
            if (done) {
                assertFalse(old.perform(checkNotNull(button)))
                assertFalse(next.perform(button))
            }
            assertEquals(saved, next.cancel())
        }
    }

    @Test fun interruptedWarningNeedsACompletedRetryAndExplicitContinue() {
        var calls = 0
        val view = AccessibleTimedReturn(timed, labels, { error("no scene") }) { ++calls }
        assertTrue(view.perform(view.read(labels.phone)))
        val cancelled = checkNotNull(view.takeSpeech())
        assertTrue(view.finish(cancelled, false))
        assertNull(view.button)
        val retry = checkNotNull(view.takeSpeech())
        assertFalse(view.finish(cancelled, true))
        assertTrue(view.finish(retry, true))
        assertFalse(view.perform(Button(Action.Continue, labels.proceed)))
        assertEquals(0, calls)
        assertTrue(view.perform(checkNotNull(view.button)))
        assertEquals(1, view.host)
    }

    @Test fun refusedSelectionConsumesThePressAndBlocksNestedCallbacks() {
        lateinit var view: AccessibleTimedReturn<Int>
        lateinit var current: Button
        var calls = 0
        view = AccessibleTimedReturn(timed, labels, { error("no scene") }) {
            assertNull(view.takeSpeech())
            assertFalse(view.perform(current))
            assertNull(view.cancel())
            if (++calls == 1) null else 7
        }
        assertTrue(view.perform(view.read(labels.phone)))
        val warning = view.screen
        current = view.read(labels.resume)
        assertFalse(view.perform(current))
        assertFalse(view.perform(current))
        assertSame(warning, view.screen)
        assertNull(view.host)
        current = view.read(labels.resume)
        assertTrue(view.perform(current))
        assertEquals(2, calls)
        assertEquals(7, view.host)
    }
}
