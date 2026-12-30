package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.composer.OptionTray
import studio.apps.chat.composer.View
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.query.OptionView
import studio.engine.session.SaveHealth
import studio.engine.session.committed
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.PlaceDef
import studio.ui.phone.lock.AccessibleTimedReturn
import studio.ui.phone.lock.MemoryA11y.Button
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MemoryA11y.Return
import studio.ui.phone.lock.MidEpisodeReturn.Closed
import studio.ui.phone.lock.MidEpisodeReturn.Page
import studio.ui.phone.lock.MidEpisodeReturn.Question
import studio.ui.phone.lock.MidEpisodeReturn.Saved
import studio.ui.phone.lock.MidEpisodeReturn.Windows
import studio.ui.phone.notify.Arrival
import studio.ui.phone.scene.AwayScene
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.ReturnToPhone
import studio.ui.phone.scene.SceneTransitions
import studio.ui.phone.shell.DirectorState
import studio.ui.phone.shell.OpContext
import studio.ui.phone.shell.PageReturns
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SessionNavigation
import studio.ui.phone.shell.SessionState
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.TitleSession
import studio.ui.phone.shell.pageReturn

/** The return presenter owns the warning. All playback generations claim one serial store and slot. */
internal class LifecycleReturnTest {
    private val labels = Labels("Phone", "Question", "Page", "Call", "Resume", "Continue")
    private val close = StoryInstant(495)
    private val save = DeadlineSave(4, 0, DeadlineState(0, 25_000, 20_000, close))
    private val resumeAt = 86_400_000L

    private fun Host.replace() = Host(current, restored = true, slot = slot, store = this)

    private fun Host.visit(
        resumed: () -> Boolean = { true },
        confirm: (Any) -> Boolean = { true },
        restart: () -> Any? = {
            now = resumeAt
            owner.lifecycle(resumeAt, emptySet())
            owner.run
        },
    ): AccessibleTimedReturn<Any> {
        val receipt = current
        val state = assertNotNull(receipt.wait)
        val saved = Saved(question = Question(emptyList(), emptyList()), windows = Windows(state.remainingMs))
        return assertNotNull(AccessibleTimedReturn.deadline(saved, labels, resumed, {
            state.remainingMs.takeIf { current == receipt && owner.snapshot == state }
        }, view::holdForReturn, owner::run, { run ->
            assertSame(run, owner.run)
            lifecycle(resumeAt, DeadlinePause.APP)
        }, { active ->
            view.anchor(resumeAt, state.remainingMs, active)
            confirm(active)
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

    private fun MountedReplies.warning(host: Host, selected: () -> Boolean = { true }): AccessibleTimedReturn<Any> {
        val previous = playback.deadline.value
        val frame = actor.state.value
        val foreground = access.current
        val resumed = { foreground() && selected() }
        return host.visit(resumed, confirm = { active ->
            assertNull(host.queue(Site.HEADER).present())
            playback.holdReplies(previous, frame, host.view.strip, active, resumed)
        })
    }

    @Test fun rejectedProviderKeepsActionsAndOpeningHiddenAndCannotDisposeANewerMount() {
        val provider = MountedReplies()
        val host = Host(save)
        assertNull(host.queue(Site.HEADER, locked = true).present())
        host.lifecycle(0)
        provider.actor.output.offer(provider.initial.copy(view = View()))
        assertNull(provider.mount(host, provider.initial))
        assertNull(host.view.actions)
        assertFalse(host.slot.isPresented(host.view.strip))
        assertTrue(host.heard.isEmpty())
        val stale = host.queue(Site.HEADER)
        assertNull(stale.present { surface ->
            host.view.publishOptions(surface, emptyList())
            host.view.announceProgress()
            assertNull(host.view.actions)
            assertTrue(host.heard.isEmpty())
            assertNotNull(provider.mount(host))
            false
        })
        stale.dispose()
        assertEquals(listOf("Closes at 08:15"), host.heard)
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(close to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
        assertTrue(provider.actor.ordinary.isEmpty())
    }

    @Test fun rejectedConfirmationAndRetiredForegroundBothNeedANewWarning() {
        val provider = MountedReplies()
        val host = Host(save, restored = true)
        val first = provider.warning(host)
        val stale = first.continueButton()
        provider.actor.output.offer(provider.initial.copy(view = View()))
        assertFalse(first.perform(stale))
        assertSame(Closed, first.screen)
        assertNull(host.owner.run)
        val second = provider.warning(host)
        val press = second.continueButton()
        provider.life.cycle()
        assertFalse(second.perform(press))
        assertNull(host.owner.run)
        assertNull(host.queue(Site.HEADER).present())
        val current = provider.warning(host)
        assertTrue(current.perform(current.continueButton()))
        assertNull(provider.tray())
        assertNotNull(provider.mount(host))
        assertTrue(host.heard.isEmpty())
        assertTrue(host.actions.options[1].invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertTrue(provider.confirmed.isEmpty())
        assertEquals(1, host.exits)
    }

    @Test fun aDelayedRouteCannotPublishTheRunThatReplacedItsConfirmingVisit() {
        val provider = MountedReplies()
        val host = Host(save, restored = true)
        val receipt = host.current
        val resumed = provider.access.current
        val previous = provider.playback.deadline.value
        lateinit var late: () -> Boolean
        lateinit var replacement: Any
        val old = host.visit(resumed, confirm = { run ->
            assertTrue(provider.playback.holdReplies(previous, provider.initial, host.view.strip, run, resumed))
            val route = host.view.PhoneReturn({ "question" }) { error("stale route") }
            route.opened("question")
            late = route::afterNavigation
            host.lifecycle(resumeAt, DeadlinePause.APP)
            host.lifecycle(resumeAt)
            replacement = assertNotNull(host.owner.run)
            assertTrue(replacement !== run)
            true
        })
        assertFalse(old.perform(old.continueButton()))
        assertSame(Closed, old.screen)
        assertFalse(late())
        assertSame(replacement, host.owner.run)
        assertSame(receipt, host.current)
        assertNull(provider.tray())
        assertNull(provider.mount(host))
        val next = host.view.PhoneReturn({ "question" }) { assertNotNull(provider.mount(host)) }
        next.opened("question")
        assertTrue(next.afterNavigation())
        assertFalse(late())
        assertTrue(host.heard.isEmpty())
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(close to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun providerReplacementDuringRouteReadCannotOpenTheExistingPage() {
        val shell = ShellReturnTest().Visit()
        val host = shell.host
        val stack = shell.stack
        var cues = 0
        shell.phone.wakeAndCue(stack) { cues++ }
        assertTrue(shell.phone.choose(stack, 1))
        assertTrue(shell.update())
        val provider = MountedReplies()
        assertNotNull(provider.mount(host))
        val oldActions = host.actions
        val oldTray = assertNotNull(provider.tray())
        val playback = provider.playback
        val previous = playback.deadline.value
        val run = assertNotNull(host.owner.run)
        val receipt = host.current
        val resumed = provider.access.current
        val target = shell.controller.state.current
        val late = host.view.PhoneReturn({
            val page = shell.controller.state.current
            assertTrue(playback.holdReplies(previous, provider.initial, host.view.strip, run, resumed))
            page
        }) { error("withdrawn provider published") }
        late.opened(target) { resumed() && playback.deadline.value === previous }
        assertFalse(late.afterNavigation())
        assertTrue(resumed())
        assertSame(target, shell.controller.state.current)
        assertSame(run, host.owner.run)
        assertSame(receipt, host.current)
        val held = playback.deadline.value
        late.opened(target) { true }
        assertFalse(late.afterNavigation())
        assertNull(provider.mount(host))
        assertNull(provider.tray())
        assertFalse(oldTray.pick(1, host.now))
        assertFalse(oldActions.letTimePass.invoke())
        assertSame(held, playback.deadline.value)
        val fresh = host.view.PhoneReturn({ shell.controller.state.current }) { assertNotNull(provider.mount(host)) }
        fresh.opened(target) { resumed() && playback.deadline.value === held }
        assertTrue(fresh.afterNavigation())
        assertFalse(late.afterNavigation())
        assertTrue(host.actions.options[1].invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
        assertEquals(listOf("Closes at 08:15"), host.heard)
        shell.phone.wakeAndCue(stack) { cues++ }
        assertEquals(1, cues)
    }

    private fun Return.enterPage() {
        val speech = assertNotNull(takeSpeech())
        assertEquals(listOf(labels.page), speech.parts)
        assertTrue(finish(speech, true))
        assertTrue(perform(assertNotNull(button)))
        assertNotNull(playing)
    }

    private inner class PageVisit(locked: Boolean) {
        val host = Host(save, restored = true)
        private val receipt = host.current
        val provider = MountedReplies()
        val route = PhoneRoute.App(AppId("chat"), ThreadId("question"))
        val shell = ShellController<ThreadId>(PhoneUiState(locked = locked), {}, {}, {})
        val away = AwayScene()
        val saved = Saved(page = Page(emptyList(), emptyList()))
        private val warnings = mutableListOf<AccessibleTimedReturn<Any>>()
        private var cues = 0
        private lateinit var stack: ReturnToPhone.LockStack<PhoneRoute.App<ThreadId>>

        fun gate(owner: Host = host) = owner.view.PhoneReturn({
            shell.state.current.takeUnless { shell.state.locked }
        }) {
            warnings.add(provider.warning(owner, ::stillSelected))
        }

        fun present(phone: ReturnToPhone<PhoneRoute.App<ThreadId>>, silent: Boolean = false) {
            val transitions = SceneTransitions(PlaceSceneLayer(PlaceBackdrop(PlaceDef(PlaceId("room"), "Room"))))
            val id = if (silent) 2L else 1L
            assertNotNull(away.enter(id, transitions, "mark"))
            val row = ReturnToPhone.Timed(Arrival(1, route, "Sender", "Body"), close)
            assertNotNull(phone.present(id, false, route.copy(), if (silent) emptyList() else listOf(row), !silent))
            if (silent) return
            stack = assertNotNull(phone.stack)
            phone.wakeAndCue(stack) { cues++ }
            assertTrue(phone.choose(stack, 0))
        }

        fun checkHeld() {
            assertTrue(warnings.isEmpty())
            assertSame(receipt, host.current)
            assertNull(host.owner.run)
            for (site in Site.entries) assertNull(host.queue(site).present())
        }

        fun startWarning(
            fresh: Return,
            current: MessengersA11y.Deadline.PhoneReturn<PhoneRoute<ThreadId>> = gate(),
        ): AccessibleTimedReturn<Any> {
            val playing = assertNotNull(fresh.playing)
            current.opened(route) { fresh.playing === playing }
            shell.dispatch(PhoneAction.Lock)
            assertFalse(current.afterNavigation())
            shell.dispatch(PhoneAction.Unlock)
            assertTrue(current.afterNavigation())
            assertFalse(current.afterNavigation())
            return warnings.single().also { warnings.clear() }
        }

        fun finish(phone: ReturnToPhone<PhoneRoute.App<ThreadId>>, fresh: Return, stale: () -> Boolean) {
            val warning = startWarning(fresh)
            assertFalse(stale())
            val proceed = warning.continueButton()
            assertNull(host.owner.run)
            assertNull(host.view.actions)
            assertTrue(warning.perform(proceed))
            assertNotNull(provider.mount(host))
            assertFalse(stale())
            checkPass(phone, host)
        }

        fun checkPass(phone: ReturnToPhone<PhoneRoute.App<ThreadId>>, active: Host) {
            val pass = active.actions.letTimePass
            assertTrue(pass.invoke())
            assertFalse(pass.invoke())
            assertEquals(resumeAt, active.now)
            assertEquals(close to Input.Timeout(0), host.inputs.single())
            assertEquals(1, active.exits)
            assertTrue(active.heard.isEmpty())
            assertTrue(active.ticks.isEmpty())
            phone.wakeAndCue(stack) { cues++ }
            assertEquals(1, cues)
        }
    }

    @Test fun aSecondLockWithdrawsContinueEvenWhenTheRecapKeepsPlaying() = with(PageVisit(locked = false)) {
        shell.dispatch(PhoneAction.OpenApp(route.app, route.route))
        lateinit var page: Return
        val phone = PageReturns(away, provider.access, { shell }, { error("same recap") }) { _, bind ->
            page = assertNotNull(bind(saved, labels))
        }.phone
        present(phone)
        page.enterPage()
        val playing = assertNotNull(page.playing)
        val selection = gate()
        val warning = startWarning(page, selection)
        val proceed = warning.continueButton()
        val release = host.view.holdForReturn()
        assertSame(playing, page.playing)
        assertNull(warning.button)
        assertFalse(selection.stillSelected())
        assertFalse(warning.perform(proceed))
        assertSame(Closed, warning.screen)
        checkHeld()
        assertTrue(release())
        finish(phone, page) { warning.perform(proceed) }
    }

    private enum class Interrupt { BEFORE_OPEN, REGISTRATION, BEFORE_ROUTE, ROUTE, AFTER_ROUTE }

    @Test fun replacingAPageBeforeOpenOrInsideRouteReadCannotWithdrawTheNewWarning() =
        replacePage(Interrupt.BEFORE_OPEN, Interrupt.ROUTE)

    @Test fun anOwnerCheckCannotPublishThroughANestedShellUpdateBeforeReplacement() =
        replacePage(Interrupt.REGISTRATION, Interrupt.BEFORE_ROUTE, Interrupt.AFTER_ROUTE)

    private fun replacePage(vararg interruptions: Interrupt) {
        for (at in interruptions) with(PageVisit(locked = false)) {
            shell.dispatch(PhoneAction.OpenApp(route.app, route.route))
            val visit = assertNotNull(shell.pageVisit.value)
            lateinit var phone: ReturnToPhone<PhoneRoute.App<ThreadId>>
            lateinit var old: Return
            lateinit var warning: AccessibleTimedReturn<Any>
            lateinit var proceed: Button
            var cancelled = false
            var checking = Interrupt.REGISTRATION
            val leaving = host.view.PhoneReturn({
                val committed = shell.state.current
                if (at == Interrupt.ROUTE) present(phone, silent = true)
                checking = Interrupt.AFTER_ROUTE
                committed
            }) { error("withdrawn page published") }
            phone = PageReturns(away, provider.access, { shell }, {
                assertSame(old, it)
                leaving.dispose()
                cancelled = true
                leaving.opened(route) { error("late open read the withdrawn page") }
                assertFalse(leaving.afterNavigation())
                checkHeld()
            }) { target, bind ->
                assertEquals(route, target)
                val page = assertNotNull(bind(saved, labels))
                page.enterPage()
                if (cancelled) {
                    warning = startWarning(page)
                    proceed = warning.continueButton()
                } else {
                    old = page
                }
            }.phone
            present(phone)
            val playing = assertNotNull(old.playing)
            if (at == Interrupt.BEFORE_OPEN) {
                present(phone, silent = true)
            } else {
                var interrupted = false
                leaving.opened(route) {
                    val selected = old.playing === playing
                    if (checking == at && !interrupted) {
                        interrupted = true
                        assertFalse(leaving.afterNavigation())
                        checkHeld()
                        present(phone, silent = true)
                    }
                    selected
                }
                checking = Interrupt.BEFORE_ROUTE
                assertFalse(leaving.afterNavigation())
            }
            assertTrue(cancelled)
            assertSame(visit, shell.pageVisit.value)
            assertNull(old.playing)
            leaving.dispose()
            assertFalse(leaving.stillSelected())
            assertFalse(leaving.afterNavigation())
            assertSame(proceed, warning.button)
            assertTrue(warning.perform(proceed))
            assertNotNull(provider.mount(host))
            checkPass(phone, host)
        }
    }

    @Test fun disposingDuringContinueRevokesOnlyTheDepartingWarning() {
        for (replaceFirst in listOf(false, true)) with(PageVisit(locked = false)) {
            shell.dispatch(PhoneAction.OpenApp(route.app, route.route))
            lateinit var page: Return
            val phone = PageReturns(away, provider.access, { shell }, { error("same page") }) { _, bind ->
                page = assertNotNull(bind(saved, labels))
            }.phone
            present(phone)
            page.enterPage()
            val old = gate()
            val warning = startWarning(page, old)
            val proceed = warning.continueButton()
            val receipt = host.current
            val flow = provider.playback.deadline
            val previous = flow.value
            lateinit var next: Host
            lateinit var fresh: AccessibleTimedReturn<Any>
            lateinit var button: Button
            fun replace() {
                next = host.replace()
                assertEquals(receipt.copy(revision = receipt.revision + 1), next.current)
                fresh = startWarning(page, gate(next))
                button = fresh.continueButton()
            }
            runBlocking {
                val observer = launch(Dispatchers.Unconfined) {
                    flow.first { it !== previous }
                    assertNotNull(host.owner.run)
                    assertSame(receipt, host.current)
                    assertTrue(old.stillSelected())
                    if (replaceFirst) replace()
                    old.dispose()
                    assertNull(warning.cancel())
                    assertFalse(old.stillSelected())
                    assertFalse(warning.perform(proceed))
                }
                assertFalse(warning.perform(proceed))
                observer.join()
            }
            assertSame(Closed, warning.screen)
            assertNull(host.owner.run)
            assertEquals(0, host.exits)
            if (!replaceFirst) {
                checkHeld()
                replace()
            }
            val claimed = next.current
            old.dispose()
            assertSame(button, fresh.button)
            assertFalse(fresh.perform(proceed))
            if (replaceFirst) {
                // The first failure replaced the provisional provider after this warning captured it.
                assertFalse(fresh.perform(button))
                assertSame(Closed, fresh.screen)
                assertNull(next.owner.run)
                assertSame(claimed, next.current)
                assertNull(provider.tray())
                val expired = button
                fresh = startWarning(page, gate(next))
                button = fresh.continueButton()
                assertFalse(fresh.perform(expired))
            }
            assertTrue(fresh.perform(button))
            assertSame(claimed, next.current)
            assertNotNull(provider.mount(next))
            old.dispose()
            assertFalse(old.afterNavigation())
            checkPass(phone, next)
        }
    }

    @Test fun replacementInsideContinueConfirmationPausesOnlyTheLosingRun() {
        for (eager in listOf(false, true)) with(PageVisit(locked = false)) {
            shell.dispatch(PhoneAction.OpenApp(route.app, route.route))
            val visit = assertNotNull(shell.pageVisit.value)
            lateinit var page: Return
            val phone = PageReturns(away, provider.access, { shell }, { assertNull(it.playing) }) { _, bind ->
                page = assertNotNull(bind(saved, labels))
            }.phone
            present(phone)
            page.enterPage()
            val playing = assertNotNull(page.playing)
            val selection = gate()
            val warning = startWarning(page, selection)
            val proceed = warning.continueButton()
            val receipt = host.current
            val flow = provider.playback.deadline
            val previous = flow.value
            lateinit var next: Host
            lateinit var winner: Any
            fun restart() {
                assertEquals(receipt.copy(revision = receipt.revision + 1), next.current)
                page.enterPage()
                val fresh = startWarning(page, gate(next))
                assertFalse(fresh.perform(proceed))
                assertTrue(fresh.perform(fresh.continueButton()))
                winner = assertNotNull(next.owner.run)
                assertNull(provider.tray())
                assertNotNull(provider.mount(next))
            }
            runBlocking {
                val observer = launch(Dispatchers.Unconfined) {
                    flow.first { it !== previous }
                    val losing = assertNotNull(host.owner.run)
                    assertTrue(selection.stillSelected())
                    assertNull(provider.tray())
                    if (eager) next = host.replace() else gate()
                    assertSame(playing, page.playing)
                    assertFalse(selection.stillSelected())
                    present(phone, silent = true)
                    assertFalse(warning.perform(proceed))
                    if (eager) restart()
                    assertSame(losing, host.owner.run)
                }
                assertFalse(warning.perform(proceed))
                observer.join()
            }
            assertSame(visit, shell.pageVisit.value)
            assertSame(Closed, warning.screen)
            assertNull(host.owner.run)
            assertNull(host.view.actions)
            assertTrue(host.inputs.isEmpty())
            assertEquals(0, host.exits)
            if (!eager) {
                checkHeld()
                next = host.replace()
                restart()
            }
            assertSame(winner, next.owner.run)
            assertFalse(warning.perform(proceed))
            assertTrue(host.heard.isEmpty())
            assertTrue(host.ticks.isEmpty())
            checkPass(phone, next)
        }
    }

    @Test fun replacingTheRecapDuringTheWarningRejectsLateSpeechAndAnOfferedContinue() =
        replaceDuringWarning(cancel = false)

    @Test fun disposingTheDepartingPageBeforeCancellingItsWarningKeepsTheNewPageHeld() =
        replaceDuringWarning(cancel = true)

    private fun replaceDuringWarning(cancel: Boolean) {
        for (completed in listOf(false, true)) with(PageVisit(locked = false)) {
            shell.dispatch(PhoneAction.OpenApp(route.app, route.route))
            val visit = assertNotNull(shell.pageVisit.value)
            host.lifecycle(0)
            assertNotNull(provider.mount(host))
            val pass = host.actions.letTimePass
            host.lifecycle(0, DeadlinePause.APP)
            val publication = provider.playback.deadline.value
            lateinit var page: Return
            lateinit var cancelled: (Return) -> Unit
            val phone = PageReturns(away, provider.access, { shell }, { cancelled(it) }) { target, bind ->
                assertEquals(route, target)
                page = assertNotNull(bind(saved, labels))
            }.phone
            present(phone)
            val old = page
            old.enterPage()
            val selected = gate()
            val warning = startWarning(old, selected)
            assertTrue(warning.perform(warning.read(labels.question)))
            val speech = assertNotNull(warning.takeSpeech())
            assertEquals(listOf(labels.resume), speech.parts)
            if (completed) assertTrue(warning.finish(speech, true))
            val proceed = if (completed) assertNotNull(warning.button) else null
            cancelled = {
                assertSame(old, it)
                assertNull(old.playing)
                if (cancel) {
                    selected.dispose()
                    assertNotNull(warning.cancel())
                    assertFalse(selected.stillSelected())
                }
                if (proceed == null) assertFalse(warning.finish(speech, true))
                else assertFalse(warning.perform(proceed))
            }
            present(phone, silent = true)
            assertSame(visit, shell.pageVisit.value)
            assertSame(Closed, warning.screen)
            assertNull(warning.button)
            assertFalse(pass.invoke())
            assertSame(publication, provider.playback.deadline.value)
            assertTrue(host.inputs.isEmpty())
            checkHeld()
            page.enterPage()
            finish(phone, page, pass.invoke)
        }
    }

    @Test fun queuedNavigationCannotBorrowARecapAfterTheBindOfferExpires() = with(PageVisit(locked = true)) {
        val session = TitleSession(SessionState(DirectorState(locked = true)))
        val navigation = SessionNavigation(shell, session) { route }
        var page: Return? = null
        lateinit var expired: () -> Return?
        val queued = gate()
        val phone = PageReturns(away, provider.access, { shell }, { error("no bound page") }) { target, bind ->
            if (shell.state.locked) {
                navigation.open(OpContext.InThread(target.route))
                assertNull(bind(saved, labels))
                expired = { bind(saved, labels) }
                queued.opened(target) { page?.playing != null }
                assertFalse(queued.afterNavigation())
            } else {
                page = assertNotNull(bind(saved, labels))
            }
        }.phone
        present(phone)
        assertTrue(shell.state.locked)
        session.value = SessionState(DirectorState(locked = false))
        navigation.update(session.value)
        assertEquals(route, shell.state.current)
        assertNull(expired())
        assertFalse(queued.afterNavigation())
        present(phone, silent = true)
        val fresh = assertNotNull(page)
        fresh.enterPage()
        assertNull(expired())
        assertFalse(queued.afterNavigation())
        checkHeld()
        finish(phone, fresh, queued::afterNavigation)
    }

    @Test fun selectingTheSamePageDuringUnlockWithdrawsThePendingRecapBeforeOneWarningAndPass() =
        with(PageVisit(locked = false)) {
            shell.dispatch(PhoneAction.OpenApp(route.app, route.route))
            val visit = assertNotNull(shell.pageVisit.value)
            val cancelled = mutableListOf<Return>()
            lateinit var page: Return
            val phone = PageReturns(away, provider.access, { shell }, { cancelled.add(it) }) { target, bind ->
                assertEquals(route, target)
                page = assertNotNull(bind(saved, labels))
            }.phone
            present(phone)
            val old = page
            old.enterPage()
            val selected = assertNotNull(old.playing)
            val pending = host.view.PhoneReturn({
                val committed = shell.state.current
                present(phone, silent = true)
                committed
            }) { error("withdrawn recap released the warning") }
            pending.opened(route) { old.playing === selected }
            shell.dispatch(PhoneAction.Lock)
            assertFalse(pending.afterNavigation())
            assertTrue(cancelled.isEmpty())
            shell.dispatch(PhoneAction.Unlock)
            assertFalse(pending.afterNavigation())
            assertSame(visit, shell.pageVisit.value)
            assertSame(old, cancelled.single())
            assertNull(old.playing)
            assertFalse(pending.afterNavigation())
            checkHeld()
            page.enterPage()
            finish(phone, page, pending::afterNavigation)
        }

    @Test fun withdrawingTheSelectedPageDuringRouteReadRequiresAFreshRecapBeforeTheWarning() {
        for (move in listOf(true, false)) {
            val shell = ShellReturnTest().Visit()
            val stack = shell.stack
            var cues = 0
            shell.phone.wakeAndCue(stack) { cues++ }
            assertTrue(shell.phone.choose(stack, 1))
            assertTrue(shell.update())
            shell.host.lifecycle(0, DeadlinePause.APP)
            val host = shell.host.replace()
            val receipt = host.current
            val provider = MountedReplies()
            val controller = shell.controller
            val target = controller.state.current
            val saved = Saved(page = Page(emptyList(), emptyList()))
            fun recap(): Return {
                val visit = provider.access.pageReturn { controller }
                return Return(saved, labels, { error("no scene") }, visit) { host.now }.apply { enterPage() }
            }
            val old = recap()
            val selected = assertNotNull(old.playing)
            var warnings = 0
            val stale = host.view.PhoneReturn({
                if (move) {
                    controller.dispatch(PhoneAction.Push(ThreadId("other")))
                    controller.back()
                } else {
                    assertEquals(saved, old.suspendPlay())
                }
                controller.state.current
            }) { warnings++ }
            stale.opened(target) { old.playing === selected }
            assertFalse(stale.afterNavigation())
            assertSame(target, controller.state.current)
            assertTrue(provider.access.current())
            assertNull(old.playing)
            assertFalse(stale.afterNavigation())
            assertEquals(0, warnings)
            assertSame(receipt, host.current)
            assertNull(host.owner.run)
            assertNull(provider.mount(host))
            val current = recap()
            val playing = assertNotNull(current.playing)
            lateinit var gate: AccessibleTimedReturn<Any>
            val fresh = host.view.PhoneReturn({ controller.state.current }) {
                warnings++
                gate = provider.warning(host)
            }
            fresh.opened(target) { current.playing === playing }
            assertTrue(fresh.afterNavigation())
            assertFalse(fresh.afterNavigation())
            assertFalse(stale.afterNavigation())
            assertNull(host.owner.run)
            assertTrue(gate.perform(gate.continueButton()))
            assertNotNull(provider.mount(host))
            assertTrue(host.heard.isEmpty())
            assertTrue(host.actions.letTimePass.invoke())
            assertEquals(close to Input.Timeout(0), shell.host.inputs.single())
            assertEquals(1, warnings)
            shell.phone.wakeAndCue(stack) { cues++ }
            assertEquals(1, cues)
        }
    }

    @Test fun relockDuringAPendingSaveCannotSpendTheOldFrameOrRepeatTheReturnCue() {
        val shell = ShellReturnTest().Visit()
        val stack = shell.stack
        val first = shell.host
        var cues = 0
        shell.phone.wakeAndCue(stack) { cues++ }
        assertTrue(shell.phone.choose(stack, 1))
        assertTrue(shell.update())
        val provider = MountedReplies()
        assertNotNull(provider.mount(first))
        first.tick(12_500)
        val actor = provider.actor
        val pending = provider.initial.copy(view = View())
        actor.output.offer(pending, 1)
        assertSame(provider.initial, actor.state.value)
        val stale = assertNotNull(provider.tray())
        val actions = first.actions
        assertTrue(stale.pick(1, first.now))
        assertFalse(actions.letTimePass.invoke())
        assertFalse(shell.update(SessionState(DirectorState(locked = true))))
        first.lifecycle(first.now, DeadlinePause.APP)
        provider.life.cycle()
        assertFalse(actions.options[1].invoke())
        actor.withReader {
            assertNull(stale.chosen)
            assertTrue(first.inputs.isEmpty())
            assertTrue(actor.world.reads.isEmpty())
            actor.committed(actor.run - 1, 1, pending, SaveHealth.OK)
            assertSame(provider.initial, actor.state.value)
            actor.committed(actor.run, 1, pending, SaveHealth.OK)
            assertSame(pending.view, actor.state.value.view)
            assertEquals(1, actor.state.value.committedInputs)
            assertFalse(shell.update())
            provider.finishRestore(first, stale)
        }
        assertEquals(listOf("Closes at 08:15", "Half"), first.heard)
        shell.phone.wakeAndCue(stack) { cues++ }
        assertEquals(1, cues)
    }

    private fun MountedReplies.finishRestore(first: Host, stale: OptionTray) {
        val next = first.replace()
        assertEquals(12_500L, next.owner.snapshot?.remainingMs)
        val gate = warning(next)
        assertTrue(gate.perform(gate.continueButton()))
        assertNull(tray())
        assertFalse(stale.pick(1, resumeAt))
        assertNull(mount(next, initial))
        assertNull(next.view.actions)
        assertNotNull(mount(next))
        assertTrue(next.heard.isEmpty())
        assertTrue(next.ticks.isEmpty())
        next.tick(resumeAt + 7_500)
        assertEquals(listOf("Fifth"), next.heard)
        assertEquals(listOf("tick"), next.ticks)
        val current = assertNotNull(tray())
        assertTrue(current.pick(1, next.now))
        assertSame(current.chosen, confirmed.single())
        assertEquals(listOf(Input.Choose(0, 0)), actor.world.reads)
        assertTrue(actor.ordinary.isEmpty())
        assertEquals(null to Input.Choose(0, 0), first.inputs.single())
        assertFalse(stale.pick(1, next.now))
        assertNull(next.view.actions)
        assertEquals(0, first.exits)
        assertEquals(1, next.exits)
    }
}
