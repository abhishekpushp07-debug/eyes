package studio.ui.hub

import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.CancellationException
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.ui.hub.beta.BetaFeedback
import studio.ui.hub.beta.BetaFeedback.Answer
import studio.ui.hub.beta.BetaFeedback.Event
import studio.ui.hub.beta.BetaFeedback.Play
import studio.ui.hub.beta.BetaFeedback.Question
import studio.ui.hub.beta.BetaFeedback.Revision

class BetaFeedbackTest {
    private val active = Revision()
    private val play = Play(
        active,
        listOf(
            Event.Arrival(12), Event.Wait(21, true), Event.Wait(34, false), Event.Hint(0),
            Event.Timeout(2), Event.Away(4, 55), Event.Coach(1)
        ),
        listOf(2, 0, 2, 1)
    )

    private fun filled() = checkNotNull(BetaFeedback.entry(true)).apply {
        for (question in Question.entries) answer(question, Answer.Yes)
    }

    @Test fun onlyBetaOffersTenQuestionsWithAnIndependentOptIn() {
        assertNull(BetaFeedback.entry(false))
        val entry = checkNotNull(BetaFeedback.entry(true))
        assertFalse(entry.checked)
        assertEquals(1, entry.disclosure.lines().size)
        assertTrue(entry.disclosure.contains("how you played"))
        assertTrue(entry.disclosure.contains("no personal details"))
        assertEquals("Include my playtest log and current route as numbers", entry.tickLabel)
        val prompts = Question.entries.map { it.prompt }
        assertEquals(10, prompts.size)
        assertEquals(10, prompts.distinct().size)
        assertTrue(prompts.all { it.endsWith('?') && '\n' !in it })
    }

    @Test fun everyQuestionNeedsAnAnswerBeforeReadingAnything() {
        for (missing in Question.entries) {
            val form = checkNotNull(BetaFeedback.entry(true))
            form.tick(active)
            for (question in Question.entries) if (question != missing) form.answer(question, Answer.No)
            form.answer(Question.entries.first { it != missing }, Answer.Yes)
            assertNull(form.preview { error("early read") })
            form.answer(missing, Answer.Skip)
            assertTrue(checkNotNull(form.preview { play }).text.contains("${missing.prompt} Skip\n"))
        }
    }

    @Test fun untickedFileIsExactlyTheAnswersAndCannotBeConfirmedTwice() {
        val form = filled()
        form.answer(Question.Read, Answer.No)
        form.answer(Question.Waits, Answer.Skip)
        val shown = checkNotNull(form.preview { error("unapproved read") })
        val file = checkNotNull(form.confirm(shown))
        val lines = Question.entries.map {
            val answer = when (it) {
                Question.Read -> "No"
                Question.Waits -> "Skip"
                else -> "Yes"
            }
            "${it.prompt} $answer"
        }
        assertEquals(lines.joinToString("\n", postfix = "\n"), shown.text)
        assertEquals(shown.text, file.text)
        assertEquals("feedback.txt", file.name)
        assertNull(form.confirm(shown))
    }

    @Test fun tickReadsOnceAndOnlyThePreviewedNumbersReachTheFile() {
        val form = filled()
        form.tick(active)
        val route = play.route.toMutableList()
        val log = play.log.toMutableList()
        var reads = 0
        val shown = checkNotNull(form.preview {
            reads++
            play.copy(route = route, log = log)
        })
        route.add(7)
        log.clear()
        val file = checkNotNull(form.confirm(shown, active))
        assertEquals(1, reads)
        assertEquals(shown.text, file.text)
        val plain = checkNotNull(filled().preview { null }).text
        val rows = "log\n1 12\n2 21 1\n2 34 0\n3 0\n4 2\n5 4 55\n6 1\nroute\n2\n0\n2\n1\n"
        assertEquals(plain + rows, file.text)
        assertFalse(form.checked)
        assertNull(form.confirm(shown, active))
        assertEquals(plain, form.preview { error("reused tick") }?.text)
    }

    @Test fun untickingRemovesBothSectionsAndRetiresTheShownFile() {
        val form = filled()
        form.tick(active)
        val shown = checkNotNull(form.preview { play })
        form.tick(null)
        assertNull(form.confirm(shown, active))
        val plain = checkNotNull(form.preview { error("read after withdrawal") })
        assertEquals(filled().preview { null }?.text, form.confirm(plain, active)?.text)
    }

    @Test fun editingInvalidatesEvenWhenTheAnswerIsRestored() {
        val form = filled()
        form.tick(active)
        val shown = checkNotNull(form.preview { play })
        form.answer(Question.Read, Answer.No)
        form.answer(Question.Read, Answer.Yes)
        assertNull(form.confirm(shown, active))
    }

    @Test fun onlyTheCurrentPreviewFromThisFormIsEligible() {
        val form = filled()
        val stale = checkNotNull(form.preview { null })
        val foreign = checkNotNull(filled().preview { null })
        val current = checkNotNull(form.preview { null })
        assertEquals(current.text, foreign.text)
        assertEquals(current.text, stale.text)
        assertNull(form.confirm(stale))
        assertNull(form.confirm(foreign))
        assertEquals(current.text, form.confirm(current)?.text)
    }

    @Test fun missingOrChangedSnapshotRequiresANewTick() {
        for (source in listOf(null, play.copy(revision = Revision()))) {
            val form = filled()
            form.tick(active)
            val old = checkNotNull(form.preview { play })
            assertNull(form.preview { source })
            assertFalse(form.checked)
            assertNull(form.confirm(old, active))
        }
        for (current in listOf(null, Revision())) {
            val form = filled()
            form.tick(active)
            val shown = checkNotNull(form.preview { play })
            assertNull(form.confirm(shown, current))
            assertFalse(form.checked)
            assertNull(form.confirm(shown, active))
        }
    }

    @Test fun failedNumbersNeverYieldAPartialPreview() {
        val bad = listOf(
            Event.Arrival(-1), Event.Wait(-1, false), Event.Hint(-1), Event.Timeout(-1),
            Event.Away(-1, 0), Event.Away(0, Long.MIN_VALUE), Event.Coach(-1)
        )
        val invalid = bad.map { play.copy(log = play.log + it) } + play.copy(route = listOf(0, Int.MIN_VALUE))
        for (source in invalid) {
            val form = filled()
            form.tick(active)
            assertNull(form.preview { source })
            assertFalse(form.checked)
        }
    }

    @Test fun changingConsentDuringAReadCannotRestoreThePreview() {
        val form = filled()
        form.tick(active)
        assertNull(form.preview {
            form.tick(null)
            form.tick(active)
            play
        })
    }

    @Test fun departureRetiresAnyPendingPreviewAndEndsTheVisit() {
        for (attach in listOf(true, false)) {
            val form = filled()
            if (attach) form.tick(active)
            val shown = checkNotNull(form.preview { play })
            form.retire()
            assertNull(form.confirm(shown, active))
            form.tick(active)
            for (question in Question.entries) form.answer(question, Answer.Yes)
            assertFalse(form.checked)
            assertNull(form.preview { error("read after departure") })
        }
    }

    @Test fun oversizedInputsFailInsteadOfTruncating() {
        val full = Play(active, List(4096) { Event.Arrival(0) }, List(4096) { 0 })
        val form = filled()
        form.tick(active)
        val shown = checkNotNull(form.preview { full })
        assertEquals(10 + 2 + 8192, shown.text.count { it == '\n' })
        assertNull(form.preview { full.copy(log = full.log + Event.Coach(0)) })
        assertNull(form.confirm(shown, active))
        form.tick(active)
        assertNull(form.preview { full.copy(route = full.route + 0) })
    }

    @Test fun localReadFailuresClearApprovalAndRetireThePreviousFile() {
        for (failure in listOf(IOException(), SecurityException())) {
            val form = filled()
            form.tick(active)
            val stale = checkNotNull(form.preview { play })
            assertNull(form.preview { throw failure })
            assertFalse(form.checked)
            assertNull(form.confirm(stale, active))
            assertEquals(filled().preview { null }?.text, form.preview { error("retained tick") }?.text)
        }
    }

    @Test fun interruptionAndCancellationPropagateAfterInvalidation() {
        for (failure in listOf(InterruptedIOException(), CancellationException(), IllegalStateException())) {
            val form = filled()
            form.tick(active)
            val stale = checkNotNull(form.preview { play })
            val actual = assertThrows(Exception::class.java) { form.preview { throw failure } }
            assertSame(failure, actual)
            assertFalse(form.checked)
            assertNull(form.confirm(stale, active))
        }
    }
}
