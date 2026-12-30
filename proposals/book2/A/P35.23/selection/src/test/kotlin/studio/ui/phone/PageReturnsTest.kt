package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.PlaceDef
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MemoryA11y.Return
import studio.ui.phone.lock.MidEpisodeReturn.*
import studio.ui.phone.notify.Arrival
import studio.ui.phone.scene.*
import studio.ui.phone.shell.*

internal class PageReturnsTest {
    private val life = Lifecycle()
    private val access = ResumeAccess(life).also { it.onRemembered() }
    private val route = PhoneRoute.App(AppId("chat"), "question")
    private val shell = ShellController<String>(PhoneUiState(locked = false), {}, {}, {}).apply {
        dispatch(PhoneAction.OpenApp(route.app, route.route))
    }
    private val visit = checkNotNull(shell.pageVisit.value)
    private val labels = Labels("phone", "question", "page", "call", "resume", "continue")
    private val saved = Saved(page = Page(listOf(1), listOf(null)))
    private val away = AwayScene()
    private var departure = 0L
    private val cancelled = mutableListOf<Return>()
    private var onCancel: (Return) -> Unit = {}
    private var bindNow = true
    private val offers = mutableListOf<() -> Return?>()
    private val views = mutableListOf<Return>()
    private var onMount: () -> Unit = {}
    private var onOpen: () -> Unit = {}
    private var source = saved
    private val phone = PageReturns(away, access, { onMount(); shell }, {
        cancelled.add(it)
        onCancel(it)
    }) { target, bind ->
        assertEquals(route, target)
        offers.add { bind(source, labels) }
        onOpen()
        if (bindNow) bind(source, labels)?.let(views::add)
    }.phone

    private fun present(silent: Boolean) {
        val transitions = SceneTransitions(PlaceSceneLayer(PlaceBackdrop(PlaceDef(PlaceId("room"), "Room"))))
        assertNotNull(away.enter(++departure, transitions, "mark"))
        val row = ReturnToPhone.Timed(Arrival(departure, route, "sender", "preview"), StoryInstant(60))
        val notices = if (silent) emptyList() else listOf(row)
        assertNotNull(phone.present(departure, false, route, notices, !silent))
    }

    private fun silent(): Return {
        present(true)
        return views.last()
    }

    private fun Return.read() = checkNotNull(takeSpeech()).let {
        assertTrue(finish(it, true))
        checkNotNull(button)
    }

    @Test fun sameRouteStopsSpeechBeforeOpeningAndRejectsLateCompletion() {
        val old = silent()
        val speech = checkNotNull(old.takeSpeech())
        onCancel = {
            assertSame(old, it)
            assertSame(Closed, old.screen)
            assertNull(old.suspendPlay())
            assertFalse(old.finish(speech, true))
            assertEquals(1, offers.size)
        }
        present(false)
        val stack = checkNotNull(phone.stack)
        assertFalse(phone.choose(stack, 1))
        assertTrue(cancelled.isEmpty())
        assertTrue(phone.choose(stack, 0))
        assertSame(old, cancelled.single())
        assertSame(visit, shell.pageVisit.value)
        val next = views.last()
        assertFalse(next.finish(speech, true))
        assertFalse(old.finish(speech, true))
        assertNull(old.button)
        assertTrue(next.perform(next.read()))
    }

    @Test fun rejectedSelectionKeepsTheCurrentButtonButSilentReplacementRetiresIt() {
        present(false)
        val stack = checkNotNull(phone.stack)
        assertTrue(phone.choose(stack, 0))
        val first = views.single()
        val press = first.read()
        assertFalse(phone.choose(stack, 0))
        assertTrue(cancelled.isEmpty())
        assertTrue(first.perform(press))
        val old = silent()
        val stale = old.read()
        val fresh = silent()
        assertSame(visit, shell.pageVisit.value)
        assertEquals(listOf(first, old), cancelled)
        assertNull(first.playing)
        assertFalse(old.perform(stale))
        assertFalse(fresh.perform(stale))
        assertTrue(fresh.perform(fresh.read()))
        assertNull(offers.last()())
    }

    @Test fun unusedOfferCannotBindALaterVisitAfterImmediateBackOrUnlock() {
        bindNow = false
        present(true)
        val delayed = offers.single()
        shell.dispatch(PhoneAction.Lock)
        shell.dispatch(PhoneAction.Unlock)
        assertSame(visit, shell.pageVisit.value)
        assertNull(delayed())
        shell.dispatch(PhoneAction.Push("notice"))
        shell.back()
        assertEquals(route, shell.state.current)
        assertNull(delayed())
        bindNow = true
        val current = silent()
        val button = current.read()
        shell.dispatch(PhoneAction.Push("notice"))
        shell.back()
        assertFalse(current.perform(button))
        val fresh = silent()
        assertFalse(current.perform(button))
        assertTrue(fresh.perform(fresh.read()))
    }

    @Test fun nestedReturnWhileCancellingWinsWithoutPublishingTheOuterSelection() {
        val old = silent()
        val speech = checkNotNull(old.takeSpeech())
        lateinit var inner: Return
        onCancel = { inner = silent() }
        present(true)
        assertSame(old, cancelled.single())
        assertEquals(2, offers.size)
        assertFalse(old.finish(speech, true))
        assertNull(offers.last()())
        assertTrue(inner.perform(inner.read()))
    }

    @Test fun sameVisitStillWithdrawsDeferredPublicationBeforeTheNewHold() {
        val host = Host(DeadlineSave(4, 0, DeadlineState(0, 25_000, 20_000, StoryInstant(495))), restored = true)
        val restored = host.current
        val published = mutableListOf<Return>()
        fun queue(view: Return): () -> Boolean {
            assertTrue(view.perform(view.read()))
            val navigation = host.view.PhoneReturn(
                visibleRoute = { shell.state.current.takeIf { view.playing != null } },
                publish = {
                    host.view.holdForReturn()
                    published.add(view)
                },
            )
            navigation.opened(route)
            return navigation::afterNavigation
        }

        val old = silent()
        val delayed = queue(old)
        shell.dispatch(PhoneAction.Lock)
        assertFalse(delayed())
        shell.dispatch(PhoneAction.Unlock)
        val next = silent()
        assertSame(visit, shell.pageVisit.value)
        assertFalse(delayed())
        assertTrue(published.isEmpty())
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

    @Test fun reopeningInsideMountReadCannotCancelTheNewPagesContinue() {
        val prior = silent()
        val speech = checkNotNull(prior.takeSpeech())
        lateinit var newer: Return
        lateinit var press: studio.ui.phone.lock.MemoryA11y.Button
        onMount = {
            onMount = {}
            newer = silent()
            press = newer.read()
        }
        present(true)
        assertSame(visit, shell.pageVisit.value)
        assertFalse(prior.finish(speech, true))
        assertEquals(listOf(prior), cancelled)
        assertSame(newer, views.last())
        assertTrue(newer.perform(press))
        assertFalse(newer.perform(press))
    }

    @Test fun reopeningWhileCopyingThePageKeepsOnlyTheNewSpeechOwner() {
        val old = silent()
        val stale = old.read()
        lateinit var current: Return
        source = saved.copy(page = Page(object : AbstractList<Int?>() {
            override val size = 1
            override fun get(index: Int): Int {
                source = saved
                current = silent()
                return 1
            }
        }, listOf(null)))
        present(true)
        assertSame(visit, shell.pageVisit.value)
        assertFalse(old.perform(stale))
        assertFalse(current.perform(stale))
        assertEquals(listOf(old, current), views)
        val late = checkNotNull(current.takeSpeech())
        val fresh = silent()
        assertEquals(listOf(old, current), cancelled)
        assertFalse(current.finish(late, true))
        assertTrue(fresh.perform(fresh.read()))
    }

    @Test fun lockedSecondRequestAndImmediateBackCannotAcquireAStaleBind() {
        val old = silent()
        val stale = old.read()
        val session = TitleSession(SessionState(DirectorState(locked = true)))
        val navigation = SessionNavigation(shell, session) { route }
        onOpen = { navigation.open(OpContext.InApp(route.app)) }
        present(true)
        val first = offers.last()
        present(false)
        val stack = checkNotNull(phone.stack)
        assertTrue(phone.choose(stack, 0))
        val second = offers.last()
        assertTrue(shell.state.locked)
        assertEquals(listOf(old), views)
        session.value = SessionState(DirectorState(locked = false))
        navigation.update(session.value)
        assertSame(visit, shell.pageVisit.value)
        assertNull(first())
        assertNull(second())
        assertFalse(old.perform(stale))
        val next = silent()
        val press = next.read()
        shell.dispatch(PhoneAction.Push("notice"))
        shell.back()
        assertFalse(next.perform(press))
        assertNull(first())
        assertNull(second())
        val fresh = silent()
        assertFalse(phone.choose(stack, 0))
        assertFalse(fresh.perform(press))
        assertTrue(fresh.perform(fresh.read()))
    }
}
