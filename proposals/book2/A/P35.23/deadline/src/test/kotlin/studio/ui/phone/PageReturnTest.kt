package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MemoryA11y.Return
import studio.ui.phone.lock.MidEpisodeReturn.*
import studio.ui.phone.shell.*

internal class PageReturnTest {
    private val life = Lifecycle()
    private val access = ResumeAccess(life).also { it.onRemembered() }
    private val resumed = access.current
    private val labels = Labels("phone", "question", "page", "call", "resume", "continue")
    private val saved = Saved(page = Page(listOf(1), listOf(null)))
    private val route = PhoneRoute.App(AppId("chat"), "question")
    private fun shell() = ShellController<String>(PhoneUiState(locked = false), {}, {}, {}).apply {
        dispatch(PhoneAction.OpenApp(route.app, route.route))
    }
    private var mounted = shell()
    private fun recap() = Return(saved, labels, { error("scene") }, access.pageReturn { mounted }) {
        error("ordinary return sampled time")
    }

    private fun Return.read() = checkNotNull(takeSpeech()).let {
        assertTrue(finish(it, true))
        checkNotNull(button)
    }

    private fun replace() {
        mounted.dispatch(PhoneAction.Push("notice"))
        mounted.back()
        assertEquals(route, mounted.state.current)
        assertTrue(resumed())
    }

    @Test fun immediateBackInvalidatesSpeechEvenWhenNoFrameReadTheOtherPage() {
        val old = recap()
        val speech = checkNotNull(old.takeSpeech())
        replace()
        assertFalse(old.finish(speech, true))
        assertNull(old.button)
        assertSame(Closed, old.screen)
        assertEquals(saved, old.suspendPlay())
        assertNull(old.suspendPlay())
    }

    @Test fun identicalStackOnANewShellRejectsTheOriginalAction() {
        val old = recap()
        val button = old.read()
        mounted = shell()
        assertTrue(resumed())
        assertFalse(old.perform(button))
        val next = recap()
        assertFalse(next.perform(button))
        assertTrue(next.perform(next.read()))
    }

    @Test fun noPageCannotAcquireAuthorityLaterAndARealVisitStillRequiresForeground() {
        mounted.dispatch(PhoneAction.Home)
        val absent = recap()
        mounted.dispatch(PhoneAction.OpenApp(route.app, route.route))
        assertNull(absent.takeSpeech())
        val active = recap()
        val button = active.read()
        life.cycle()
        assertFalse(active.perform(button))
        assertNull(active.playing)
    }

    @Test fun unchangedStackPreservesTheActionAndASecondPressDoesNothing() {
        val active = recap()
        val button = active.read()
        mounted.dispatch(PhoneAction.Push(route.route))
        assertTrue(active.perform(button))
        assertFalse(active.perform(button))
        assertNotNull(active.playing)
    }

    @Test fun deferredUnlockCannotPublishForTheOldPageEvenBeforeAnotherHoldExists() {
        val receipt = DeadlineSave(4, 0, DeadlineState(0, 25_000, 20_000, StoryInstant(495)))
        val host = Host(receipt, restored = true)
        val restored = host.current
        assertEquals(receipt.wait, restored.wait)
        val published = mutableListOf<Return>()
        fun queue(view: Return): () -> Boolean {
            assertTrue(view.perform(view.read()))
            val navigation = host.view.PhoneReturn(
                visibleRoute = { mounted.state.current.takeIf { view.playing != null } },
                publish = {
                    host.view.holdForReturn()
                    published.add(view)
                },
            )
            navigation.opened(route)
            return navigation::afterNavigation
        }

        val old = recap()
        val delayed = queue(old)
        mounted.dispatch(PhoneAction.Lock)
        assertFalse(delayed())
        mounted.dispatch(PhoneAction.Unlock)
        replace()
        assertFalse(delayed())
        assertTrue(published.isEmpty())
        assertNull(old.playing)
        val next = recap()
        val fresh = queue(next)
        assertFalse(delayed())
        assertTrue(fresh())
        assertFalse(fresh())
        assertSame(next, published.single())
        for (site in Site.entries) assertNull(host.queue(site).present())
        assertNull(host.owner.run)
        assertSame(restored, host.current)
        assertTrue(host.inputs.isEmpty())
        assertTrue(host.heard.isEmpty())
        assertTrue(host.ticks.isEmpty())
    }
}
