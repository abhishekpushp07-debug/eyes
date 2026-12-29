package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.kernel.StoryInstant
import studio.ui.phone.lock.MemoryA11y.Button
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MemoryA11y.Return
import studio.ui.phone.lock.MidEpisodeReturn.*
import studio.ui.phone.shell.Lifecycle
import studio.ui.phone.shell.ResumeAccess

/** An ordinary recap can queue a route. A newly encountered deadline still needs a warning. */
internal class DeferredReturnTest {
    private val life = Lifecycle()
    private val access = ResumeAccess(life).also { it.onRemembered() }
    private val labels = Labels("phone", "question", "page", "call", "resume", "continue")
    private val saved = Saved(page = Page(listOf(1), listOf(null)))
    private fun visit() = Return(saved, labels, { error("no scene") }, access.current) { error("no clock") }

    private fun Return.read(): Button {
        val speech = checkNotNull(takeSpeech())
        assertEquals(listOf(labels.page), speech.parts)
        assertTrue(finish(speech, true))
        assertFalse(finish(speech, true))
        return checkNotNull(button)
    }

    @Test fun completionAfterAWholePauseAndReturnCannotEnableTheOldPage() {
        val old = visit()
        val late = checkNotNull(old.takeSpeech())
        life.cycle()
        val next = visit()
        val current = checkNotNull(next.takeSpeech())
        assertEquals(late.parts, current.parts)
        assertFalse(old.finish(late, true))
        assertFalse(next.finish(late, true))
        assertNull(old.button)
        assertNull(old.takeSpeech())
        assertSame(Closed, old.screen)
        assertEquals(saved, old.suspendPlay())
        assertNull(old.suspendPlay())
        assertTrue(next.finish(current, true))
        assertTrue(next.perform(checkNotNull(next.button)))
    }

    @Test fun equalPageAndLabelDoNotReviveContinueAfterReentry() {
        val old = visit()
        val stale = old.read()
        life.cycle()
        val next = visit()
        val current = next.read()
        assertEquals(stale.label, current.label)
        assertNull(old.button)
        assertFalse(old.perform(stale))
        assertFalse(next.perform(stale))
        assertFalse(old.perform(current))
        assertTrue(next.perform(current))
        assertFalse(next.perform(current))
        assertEquals(saved.page, (next.screen as Playing).page)
    }

    @Test fun leavingAfterContinueWithdrawsTheRouteWhileRetainingOneSnapshot() {
        val old = visit()
        assertTrue(old.perform(old.read()))
        assertNotNull(old.playing)
        life.cycle()
        assertNull(old.playing)
        assertSame(Closed, old.screen)
        assertEquals(saved, old.suspendPlay())
        assertNull(old.suspendPlay())
    }

    @Test fun aForgottenOwnerCannotStartAnotherReading() {
        val old = visit()
        access.onForgotten()
        assertNull(old.takeSpeech())
        assertNull(visit().takeSpeech())
        assertSame(Closed, old.screen)
    }

    @Test fun aDeferredUnlockCannotPublishForARetiredVisitOrConsumeTheReplacementHold() {
        val receipt = DeadlineSave(4, 0, DeadlineState(0, 25_000, 20_000, StoryInstant(495)))
        val host = Host(receipt, restored = true)
        var visible: String? = null
        val published = mutableListOf<Return>()
        fun queue(view: Return): () -> Boolean {
            val navigation = host.view.PhoneReturn(
                visibleRoute = { visible.takeIf { view.playing != null } },
                publish = {
                    // Transfer to the warning owner without activating the timer.
                    host.view.holdForReturn()
                    published.add(view)
                },
            )
            assertTrue(view.perform(view.read()))
            navigation.opened("question")
            return navigation::afterNavigation
        }

        val stale = queue(visit())
        assertFalse(stale())
        life.cycle()
        visible = "question"
        assertFalse(stale())
        assertTrue(published.isEmpty())
        assertNull(host.queue(Site.HEADER).present())
        visible = "other"
        val next = visit()
        val fresh = queue(next)
        assertFalse(fresh())
        visible = "question"
        assertFalse(stale())
        assertTrue(fresh())
        assertFalse(fresh())
        assertFalse(stale())
        assertSame(next, published.single())
        for (site in Site.entries) assertNull(host.queue(site).present())
        assertNull(host.owner.run)
        assertTrue(host.inputs.isEmpty())
        assertTrue(host.heard.isEmpty())
    }
}
