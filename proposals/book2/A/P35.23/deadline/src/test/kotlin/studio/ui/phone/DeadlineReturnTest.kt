package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.query.OptionView
import studio.engine.vm.Input
import studio.kernel.StoryInstant
import studio.ui.phone.lock.AccessibleTimedReturn
import studio.ui.phone.lock.MemoryA11y.Action
import studio.ui.phone.lock.MemoryA11y.Button
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MidEpisodeReturn.*

internal class DeadlineReturnTest {
    private val labels = Labels("phone", "question", "page", "call", "resume", "continue")
    private val close = StoryInstant(495)
    private val wait = DeadlineSave(4, 0, DeadlineState(0, 25_000, 20_000, close))
    private val saved = Saved(question = Question(listOf(3), listOf(null, 4)), windows = Windows(20_000))
    private val returnAt = 3 * 86_400_000L

    private fun Host.gate(start: () -> Any? = { lifecycle(returnAt); owner.run }): AccessibleTimedReturn<Any> {
        val receipt = current
        return checkNotNull(AccessibleTimedReturn.deadline(saved, labels, {
            owner.snapshot?.remainingMs?.takeIf {
                owner.run == null && current == receipt && receipt.wait == owner.snapshot
            }
        }, view::holdForReturn, { if (owner.run === it) lifecycle(returnAt, DeadlinePause.APP) }, start))
    }

    private fun AccessibleTimedReturn<*>.read(line: String): Button {
        val speech = checkNotNull(takeSpeech())
        assertEquals(listOf(line), speech.parts)
        assertNull(button)
        assertTrue(finish(speech, true))
        assertFalse(finish(speech, true))
        assertNull(takeSpeech())
        return checkNotNull(button)
    }

    private fun AccessibleTimedReturn<*>.warning(): Button {
        assertTrue(perform(read(labels.question)))
        assertTrue(screen is ResumeNotice)
        return read(labels.resume)
    }

    @Test fun noticeThenPressThenRestartThenOnlyTheFreshHeaderCanAct() {
        val host = Host(wait, restored = true)
        val pending = host.queue(Site.HEADER)
        val receipt = host.current
        val gate = host.gate()
        val locked = host.queue(Site.QUESTION_BAR)
        assertNull(pending.present())
        assertTrue(gate.perform(gate.read(labels.question)))
        val interrupted = checkNotNull(gate.takeSpeech())
        assertTrue(gate.finish(interrupted, false))
        assertNull(gate.button)
        val button = gate.read(labels.resume)
        assertFalse(gate.finish(interrupted, true))
        assertFalse(gate.perform(Button(Action.Continue, labels.proceed)))
        assertNull(host.owner.run)
        assertNull(host.view.actions)
        assertSame(receipt, host.current)
        assertTrue(gate.perform(button))
        assertFalse(gate.perform(button))
        assertSame(checkNotNull(gate.host), host.owner.run)
        assertEquals(saved.question, (gate.screen as Playing).question)
        assertNull(gate.takeSpeech())
        assertNull(locked.present())
        assertNull(host.view.actions)
        assertEquals(wait.wait, host.owner.snapshot)
        host.header(listOf(OptionView(0, "Current", false)))
        assertTrue(host.heard.isEmpty())
        host.tick(returnAt + 7_500)
        assertEquals(listOf("Half"), host.heard)
        assertTrue(host.actions.options.single().invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun withdrawingTheReceiptAtEqualTimeNeverReleasesOrRestarts() {
        val host = Host(wait, restored = true)
        val gate = host.gate { error("withdrawn") }
        val button = gate.warning()
        host.current = host.current.copy(revision = host.current.revision + 1)
        assertFalse(gate.perform(button))
        assertSame(Closed, gate.screen)
        assertNull(gate.takeSpeech())
        assertNull(host.queue(Site.HEADER).present())
        assertNull(host.owner.run)
        assertTrue(host.inputs.isEmpty())
    }

    @Test fun aReplacementHoldDefeatsAnOlderContinueEvenForTheSameReceipt() {
        val host = Host(wait, restored = true)
        val first = host.gate { error("superseded") }
        val stale = first.warning()
        val next = host.gate()
        assertFalse(first.perform(stale))
        assertSame(Closed, first.screen)
        assertNull(host.queue(Site.HEADER).present())
        assertNull(host.owner.run)
        assertTrue(next.perform(next.warning()))
        host.header(emptyList())
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(close to Input.Timeout(0), host.inputs.single())
    }

    @Test fun aCancelledVisitLeavesTheHeldRouteInaccessible() {
        val host = Host(wait, restored = true)
        val first = host.gate { error("cancelled") }
        val stale = first.warning()
        assertEquals(saved, first.cancel())
        assertFalse(first.perform(stale))
        assertNull(host.queue(Site.QUESTION_BAR).present())
        val next = host.gate()
        assertFalse(next.perform(stale))
        assertTrue(next.perform(next.warning()))
        host.tick(returnAt + 19_999)
        assertEquals(1L, host.owner.snapshot?.remainingMs)
        host.tick(returnAt + 20_000)
        assertEquals(close to Input.Timeout(0), host.inputs.single())
    }

    @Test fun invalidOrUnownedWindowsCannotTakeTheCurrentHold() {
        val host = Host(wait, restored = true)
        val original = host.gate()
        val button = original.warning()
        for (window in listOf(Windows(), Windows(0), Windows(19_999), Windows(20_000, 1),
            Windows(20_000, ring = Ring(0, 2, 3)))) {
            assertNull(AccessibleTimedReturn.deadline(saved.copy(windows = window), labels,
                { host.owner.snapshot?.remainingMs }, host.view::holdForReturn, {}) { error("invalid") })
        }
        assertTrue(original.perform(button))
        assertNotNull(host.owner.run)
    }

    @Test fun aBlockedRestartCannotReuseItsRelease() {
        val host = Host(wait, restored = true)
        var attempts = 0
        val first = host.gate {
            attempts++
            host.lifecycle(returnAt, DeadlinePause.SETTINGS)
            host.owner.run
        }
        val button = first.warning()
        assertFalse(first.perform(button))
        assertFalse(first.perform(button))
        assertSame(Closed, first.screen)
        assertEquals(1, attempts)
        assertNull(host.owner.run)
        assertNull(host.queue(Site.HEADER).present())
        assertNull(host.view.actions)
        val next = host.gate()
        assertTrue(next.perform(next.warning()))
        assertEquals(wait.wait, host.owner.snapshot)
    }

    @Test fun aNewerHoldDuringRestartWinsAndTheCapturedRunIsPaused() {
        val host = Host(wait, restored = true)
        lateinit var release: () -> Boolean
        val first = host.gate {
            host.lifecycle(returnAt)
            assertNull(host.queue(Site.HEADER).present())
            release = host.view.holdForReturn()
            host.owner.run
        }
        assertFalse(first.perform(first.warning()))
        assertSame(Closed, first.screen)
        assertNull(first.host)
        assertNull(host.owner.run)
        assertEquals(wait.wait, host.owner.snapshot)
        assertNull(host.queue(Site.HEADER).present())
        assertTrue(release())
    }

    @Test fun aThrowBeforeActivationCannotOpenTheRouteOrRepeatTheAttempt() {
        val host = Host(wait, restored = true)
        val gate = host.gate { error("before activation") }
        val press = gate.warning()
        assertThrows(IllegalStateException::class.java) { gate.perform(press) }
        assertSame(Closed, gate.screen)
        assertFalse(gate.perform(press))
        assertNull(host.owner.run)
        assertNull(host.queue(Site.HEADER).present())
    }
}
