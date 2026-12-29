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
import studio.ui.phone.shell.Lifecycle
import studio.ui.phone.shell.ResumeAccess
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

    private fun Host.gate(
        resumed: () -> Boolean = { true },
        confirm: (Any) -> Boolean = { true },
        start: () -> Any? = {
            now = returnAt
            owner.lifecycle(returnAt, emptySet())
            owner.run
        },
    ): AccessibleTimedReturn<Any> {
        val receipt = current
        return checkNotNull(AccessibleTimedReturn.deadline(saved, labels, resumed, {
            owner.snapshot?.remainingMs?.takeIf { current == receipt && receipt.wait == owner.snapshot }
        }, view::holdForReturn, owner::run, {
            assertSame(it, owner.run)
            lifecycle(returnAt, DeadlinePause.APP)
        }, {
            view.anchor(returnAt, checkNotNull(owner.snapshot).remainingMs, it)
            confirm(it)
        }, start))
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
                { true }, { host.owner.snapshot?.remainingMs }, host.view::holdForReturn, host.owner::run,
                { error("pause") }, { error("confirm") }) { error("invalid") })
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

    @Test fun aPauseAndReturnBetweenSpeechAndCompletionRetiresTheWarning() {
        val life = Lifecycle()
        val access = ResumeAccess(life).also { it.onRemembered() }
        val host = Host(wait, restored = true)
        val gate = host.gate(access.current)
        assertTrue(gate.perform(gate.read(labels.question)))
        val warning = checkNotNull(gate.takeSpeech())
        life.cycle()
        assertTrue(access.current())
        assertFalse(gate.finish(warning, true))
        assertSame(Closed, gate.screen)
        assertNull(gate.button)
        assertNull(host.queue(Site.HEADER).present())
        assertNull(host.owner.run)
    }

    @Test fun pauseAndReturnAfterTheWarningRequiresANewPressForTheSameReceipt() {
        val life = Lifecycle()
        val access = ResumeAccess(life).also { it.onRemembered() }
        val host = Host(wait, restored = true)
        val gate = host.gate(access.current) { error("retired visit") }
        val button = gate.warning()
        life.cycle()
        assertNull(gate.button)
        assertFalse(gate.perform(button))
        assertSame(Closed, gate.screen)
        val next = host.gate(access.current)
        assertFalse(next.perform(button))
        assertTrue(next.perform(next.warning()))
        assertEquals(wait.wait, host.owner.snapshot)
    }

    @Test fun replacementDuringActivationPausesOnlyTheUnchangedRun() {
        val life = Lifecycle()
        val access = ResumeAccess(life).also { it.onRemembered() }
        val host = Host(wait, restored = true)
        val receipt = host.current
        val gate = host.gate(access.current, confirm = {
            life.cycle()
            assertNull(host.queue(Site.HEADER).present())
            true
        })
        assertFalse(gate.perform(gate.warning()))
        assertSame(Closed, gate.screen)
        assertNull(host.owner.run)
        assertSame(receipt, host.current)
        assertNull(host.queue(Site.HEADER).present())
        assertTrue(host.inputs.isEmpty())
    }

    @Test fun aNewRunAtTheSameSampleCannotBeAcceptedByThePreviousVisit() {
        val host = Host(wait, restored = true)
        val receipt = host.current
        lateinit var next: Any
        val gate = host.gate(confirm = { captured ->
            host.lifecycle(returnAt, DeadlinePause.APP)
            host.lifecycle(returnAt)
            next = checkNotNull(host.owner.run)
            assertNotSame(captured, next)
            true
        })
        assertFalse(gate.perform(gate.warning()))
        assertSame(Closed, gate.screen)
        assertNull(gate.host)
        assertSame(next, host.owner.run)
        assertSame(receipt, host.current)
        assertNull(host.queue(Site.HEADER).present())
        assertTrue(host.inputs.isEmpty())
    }

    @Test fun refusalCannotPauseTheNextRunOrStealItsNavigationHold() {
        val host = Host(wait, restored = true)
        val receipt = host.current
        var visible: String? = null
        lateinit var nextRun: Any
        lateinit var publish: () -> Boolean
        val gate = host.gate(confirm = { captured ->
            host.lifecycle(returnAt, DeadlinePause.APP)
            val next = host.view.PhoneReturn({ visible }) {
                host.header(listOf(OptionView(0, "Current", false)))
            }
            next.opened("question")
            publish = next::afterNavigation
            host.lifecycle(returnAt)
            nextRun = checkNotNull(host.owner.run)
            assertNotSame(captured, nextRun)
            false
        })
        val button = gate.warning()
        assertFalse(gate.perform(button))
        assertSame(nextRun, host.owner.run)
        assertSame(receipt, host.current)
        assertFalse(publish())
        assertNull(host.queue(Site.HEADER).present())
        visible = "question"
        assertTrue(publish())
        assertFalse(gate.perform(button))
        assertFalse(publish())
        assertTrue(host.actions.options.single().invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
    }

    @Test fun replacingTheWholeHostAtTheSameSampleLeavesOnlyItsActions() {
        val host = Host(wait, restored = true)
        lateinit var next: Host
        lateinit var nextRun: Any
        val gate = host.gate(confirm = {
            next = Host(wait, restored = true, slot = host.slot)
            next.lifecycle(returnAt)
            nextRun = checkNotNull(next.owner.run)
            next.header(emptyList())
            true
        })
        assertFalse(gate.perform(gate.warning()))
        assertEquals(host.current, next.current)
        assertNull(host.owner.run)
        assertNull(host.view.actions)
        assertSame(nextRun, next.owner.run)
        assertTrue(next.actions.letTimePass.invoke())
        assertEquals(close to Input.Timeout(0), next.inputs.single())
        assertTrue(host.inputs.isEmpty())
    }

    @Test fun throwingAfterActivationClosesTheVisitAndPausesItsRun() {
        val host = Host(wait, restored = true)
        val gate = host.gate(confirm = { error("during confirmation") })
        val button = gate.warning()
        assertThrows(IllegalStateException::class.java) { gate.perform(button) }
        assertSame(Closed, gate.screen)
        assertFalse(gate.perform(button))
        assertNull(host.owner.run)
        assertEquals(wait.wait, host.owner.snapshot)
        assertNull(host.queue(Site.HEADER).present())
    }
}
