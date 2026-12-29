package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.query.OptionView
import studio.engine.vm.Input
import studio.kernel.StoryInstant
import studio.ui.phone.lock.AccessibleTimedReturn
import studio.ui.phone.lock.MemoryA11y.Button
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MidEpisodeReturn.Closed
import studio.ui.phone.lock.MidEpisodeReturn.Question
import studio.ui.phone.lock.MidEpisodeReturn.Saved
import studio.ui.phone.lock.MidEpisodeReturn.Windows

/** The return presenter owns the warning. All playback generations claim one serial store and slot. */
internal class LifecycleReturnTest {
    private val labels = Labels("Phone", "Question", "Page", "Call", "Resume", "Continue")
    private val close = StoryInstant(495)
    private val save = DeadlineSave(4, 0, DeadlineState(0, 25_000, 20_000, close))
    private val resumeAt = 86_400_000L

    private fun Host.replace() = Host(current, restored = true, slot = slot, store = this)

    private fun Host.visit(restart: () -> Any? = { lifecycle(resumeAt); owner.run }): AccessibleTimedReturn<Any> {
        val receipt = current
        val state = assertNotNull(receipt.wait)
        val saved = Saved(question = Question(emptyList(), emptyList()), windows = Windows(state.remainingMs))
        return assertNotNull(AccessibleTimedReturn.deadline(saved, labels, {
            state.remainingMs.takeIf { current == receipt && owner.run == null && owner.snapshot == state }
        }, view::holdForReturn, { run ->
            if (owner.run === run) lifecycle(resumeAt, DeadlinePause.APP)
        }, restart))
    }

    private fun AccessibleTimedReturn<*>.read(text: String): Button {
        val speech = assertNotNull(takeSpeech())
        assertEquals(listOf(text), speech.parts)
        assertNull(button)
        assertTrue(finish(speech, true))
        return assertNotNull(button)
    }

    private fun AccessibleTimedReturn<*>.continueButton(): Button {
        assertTrue(perform(read(labels.question)))
        return read(labels.resume)
    }

    @Test fun replacementInOpeningSpeechDiscardsBothKindsOfSurfaceUntilACompletedWarning() {
        for (site in Site.entries) {
            val first = Host(save)
            val queued = first.queue(site)
            first.lifecycle(0)
            lateinit var next: Host
            lateinit var gate: AccessibleTimedReturn<Any>
            first.onSpeech = {
                first.lifecycle(first.now, DeadlinePause.APP)
                next = first.replace()
                gate = next.visit()
            }
            assertNull(queued.present())
            queued.dispose()
            assertNull(next.queue(site).present())
            assertNull(first.view.actions)
            assertNull(first.owner.run)
            assertTrue(gate.perform(gate.continueButton()))
            assertNull(next.view.actions)
            next.header(listOf(OptionView(0, "Reply", false)))
            assertTrue(next.heard.isEmpty())
            assertTrue(next.actions.options.single().invoke())
            assertEquals(null to Input.Choose(0, 0), first.inputs.single())
        }
    }

    @Test fun replacingDuringHalfSuppressesTheOverdueReminderAndPreservesTheSingleShellCue() {
        val shell = ShellReturnTest().Visit()
        val first = shell.host
        val stack = shell.stack
        var cues = 0
        shell.phone.wakeAndCue(stack) { cues++ }
        assertTrue(shell.phone.choose(stack, 1))
        assertTrue(shell.update())
        val retained = first.actions
        val run = first.owner.run
        lateinit var next: Host
        lateinit var gate: AccessibleTimedReturn<Any>
        first.onSpeech = {
            assertEquals("Half", it)
            first.lifecycle(first.now, DeadlinePause.APP)
            next = first.replace()
            gate = next.visit()
        }
        first.tick(20_000)
        assertEquals(listOf("Closes at 08:15", "Half"), first.heard)
        assertTrue(first.ticks.isEmpty())
        assertFalse(retained.letTimePass.invoke())
        assertNull(first.view.checkpoint(run, 1))
        assertFalse(shell.gate.afterNavigation())
        assertTrue(gate.perform(gate.continueButton()))
        assertEquals(5_000L, next.owner.snapshot?.remainingMs)
        next.header(emptyList())
        next.tick(resumeAt + 2_500)
        next.tick(resumeAt + 5_000)
        assertTrue(next.heard.isEmpty())
        assertEquals(listOf("tick"), next.ticks)
        assertEquals(close to Input.Timeout(0), first.inputs.single())
        assertEquals(1, next.exits)
        shell.phone.wakeAndCue(stack) { cues++ }
        assertEquals(1, cues)
    }

    @Test fun cancellationDuringTheWarningRequiresFreshSpeechEvenAtIdenticalTime() {
        val first = Host(save, restored = true)
        val before = first.current
        val old = first.visit { error("cancelled restart") }
        assertTrue(old.perform(old.read(labels.question)))
        val late = assertNotNull(old.takeSpeech())
        assertNotNull(old.cancel())
        val next = first.replace()
        assertEquals(before.copy(revision = before.revision + 1), next.current)
        val gate = next.visit()
        assertFalse(old.finish(late, true))
        assertNull(old.button)
        assertTrue(gate.perform(gate.read(labels.question)))
        val current = assertNotNull(gate.takeSpeech())
        assertEquals(late.parts, current.parts)
        assertFalse(gate.finish(late, true))
        assertNull(gate.button)
        assertNull(next.owner.run)
        assertTrue(gate.finish(current, true))
        assertTrue(gate.perform(assertNotNull(gate.button)))
        assertSame(next.owner.run, gate.host)
        next.header(emptyList())
        assertTrue(next.actions.letTimePass.invoke())
        assertEquals(close to Input.Timeout(0), first.inputs.single())
    }

    @Test fun replacementDuringBlockedOrActiveRestartKeepsTheNewOwnerPaused() {
        for (blocked in listOf(true, false)) {
            val first = Host(save, restored = true)
            lateinit var next: Host
            lateinit var gate: AccessibleTimedReturn<Any>
            val old = first.visit {
                if (blocked) first.lifecycle(resumeAt, DeadlinePause.SETTINGS) else first.lifecycle(resumeAt)
                assertEquals(blocked, first.owner.run == null)
                assertNull(first.queue(Site.HEADER).present())
                next = first.replace()
                gate = next.visit()
                first.owner.run
            }
            val stale = old.continueButton()
            assertFalse(old.perform(stale))
            assertSame(Closed, old.screen)
            assertFalse(old.perform(stale))
            first.lifecycle(resumeAt)
            assertNull(first.owner.run)
            assertNull(next.owner.run)
            assertNull(next.queue(Site.HEADER).present())
            assertFalse(gate.perform(stale))
            assertTrue(gate.perform(gate.continueButton()))
            assertEquals(save.wait, next.owner.snapshot)
            next.header(listOf(OptionView(0, "Current", false)))
            next.tick(resumeAt + 7_500)
            assertEquals(listOf("Half"), next.heard)
            assertTrue(next.actions.options.single().invoke())
            assertEquals(null to Input.Choose(0, 0), first.inputs.single())
            assertEquals(0, first.exits)
            assertEquals(1, next.exits)
        }
    }
}
