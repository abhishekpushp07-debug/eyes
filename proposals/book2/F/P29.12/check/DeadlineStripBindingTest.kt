package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ChosenLine
import studio.apps.chat.composer.ConfirmedReply
import studio.apps.chat.composer.InteractionView
import studio.apps.chat.composer.Lifecycle
import studio.apps.chat.composer.OpContext
import studio.apps.chat.composer.ReplyMount
import studio.apps.chat.composer.SessionControls
import studio.apps.chat.composer.SessionState
import studio.apps.chat.composer.OptionTray
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.View
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.DeadlineSlot
import studio.apps.chat.live.DeadlineStrip
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineProfile
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineStore
import studio.engine.director.DeadlineTimer
import studio.engine.query.OptionView
import studio.engine.session.SaveHealth
import studio.engine.session.SessionActor
import studio.engine.session.TitleSession
import studio.engine.session.committed
import studio.engine.session.postTimed
import studio.engine.session.sessionMailbox
import studio.engine.vm.Input
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.ui.phone.shell.QuestionBar

/** Standalone binding across proposals. No engine internal types reach the chat source set. */
internal class DeadlineStripBindingTest {
    private val due = StoryInstant(405)
    private val start = DeadlineProfile { it * 2 }.bind(0, StoryInstant(385), due)
    private val saved = DeadlineSave(1, 0, start)

    private class Host(override var current: DeadlineSave) : DeadlineStore {
        val inputs = mutableListOf<Pair<StoryInstant?, Input>>()
        val haptics = mutableListOf<String>()
        var exits = 0
        var reject = false
        var refuseInput = false
        val slot = DeadlineSlot()
        val strip get() = slot.visible(current.occurrence, current.wait?.interaction)
        private var mounted: DeadlineStrip? = null
        var timer: DeadlineTimer? = null
            private set

        init {
            restore(current.occurrence)
        }

        fun restore(occurrence: Long) {
            val owner = DeadlineTimer.restore(occurrence, this) ?: return
            val wait = checkNotNull(owner.snapshot)
            mounted = slot.replace(occurrence, wait.interaction, wait.totalMs, wait.remainingMs, wait.closesAt)
            timer = owner
        }

        override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
            if (current != expected || reject || (refuseInput && input != null)) return false
            current = next
            if (input != null) inputs.add(at to input)
            return true
        }

        fun lifecycle(ms: Long, vararg pauses: DeadlinePause) {
            val owner = timer ?: return
            owner.lifecycle(ms, pauses.toSet())
            val state = owner.snapshot
            if (state != null) strip?.anchor(ms, state.remainingMs, owner.run)
            closeIfFinished()
        }

        fun checkpoint(ms: Long, run: Any?) {
            val owner = checkNotNull(timer)
            owner.tick(ms, run)
            if (owner.run === run && current.wait == owner.snapshot) {
                current.wait?.let { strip?.checkpoint(run, it.remainingMs)?.let(haptics::add) }
            }
            closeIfFinished()
        }

        fun queueBar(locked: Boolean): () -> DeadlineSlot.Surface? {
            val route = mounted?.let(slot::route)
            val occurrence = current.occurrence
            val interaction = QuestionBar.visible("?", "clock", locked)?.let { current.wait?.interaction }
            return { route?.present(occurrence, interaction, Site.QUESTION_BAR) }
        }

        fun bar(locked: Boolean) = queueBar(locked)()

        fun header() = checkNotNull(
            slot.route(checkNotNull(mounted))?.present(current.occurrence, current.wait?.interaction, Site.HEADER),
        )

        val mailbox = sessionMailbox()
        private var acknowledgement: (() -> Unit)? = null

        val confirmed = mutableListOf<ChosenLine>()
        val room = ThreadId("room")
        @Volatile
        var foreground = Any()
        var resumed = true
        var uiMs = 0L
        lateinit var playback: ChatPlayback

        fun tray(
            surface: DeadlineSlot.Surface,
            rows: List<OptionView>,
            spoken: String? = null,
            prompt: Int = 0,
            timed: Boolean = true,
        ): OptionTray {
            val frame = SessionState(InteractionView(prompt, rows, OpContext.InThread(room)))
            val actor = SessionActor(frame, mailbox)
            val host = ChatPlayback(TitleSession(actor), frame.playback)
            playback = host
            actor.world.selected = spoken
            return show(surface, timed)
        }

        fun show(surface: DeadlineSlot.Surface, timed: Boolean = true): OptionTray {
            val host = playback
            val previous = host.deadline.value
            val source = checkNotNull(mounted)
            val owner = checkNotNull(timer)
            val actor = host.session.actor
            val frame = host.session.state.value
            if (timed) {
                val replies = slot.Replies(source, surface, owner.run, { exits++ }) { run, index, mounted, done ->
                    actor.postTimed(frame, owner, run, index, mounted, { uiMs }) { accepted, line, closed ->
                        acknowledgement = { done(accepted, line, closed) }
                    }
                }
                check(host.publishReplies(previous, frame, replies))
            }
            return checkNotNull(projection())
        }

        fun projection(): OptionTray? {
            val scope = CoroutineScope(Dispatchers.Unconfined)
            val visit = foreground
            val controls = SessionControls(playback, scope, { resumed }, { uiMs }, playback.deadline) {
                foreground === visit
            }
            val frame = playback.session.state.value
            return controls.project(frame, BottomRequest(room), room) { confirmed.add(it) }.tray
        }

        fun dispatch(ms: Long): () -> Unit {
            uiMs = ms
            runBlocking { mailbox.tryReceive().getOrThrow().invoke() }
            return takeAcknowledgement()
        }

        fun takeAcknowledgement(): () -> Unit {
            val result = checkNotNull(acknowledgement)
            acknowledgement = null
            return result
        }

        fun deliver(ms: Long) = dispatch(ms)()

        fun removeSource() {
            mounted?.let { slot.close(it) }
            mounted = null
            timer = null
        }

        fun closeIfFinished() {
            val view = mounted ?: return
            if (timer?.snapshot == null) slot.close(view) { exits++ }
        }
    }

    @Test fun onlyAnOpenWaitAttachesAndRestoreNeverRepeatsElapsedTicks() {
        assertNull(Host(saved.copy(wait = null)).strip)
        val first = Host(saved)
        first.lifecycle(0)
        val run = assertNotNull(first.timer?.run)
        val view = assertNotNull(first.strip)
        view.draw(false, false, { 20_000 }) { _, fraction, _ -> assertEquals(0.5f, fraction) }
        assertEquals(start, first.current.wait)
        first.checkpoint(32_000, run)
        assertEquals(listOf("tick"), first.haptics)
        view.retire()
        val restored = Host(first.current)
        restored.lifecycle(0)
        val next = assertNotNull(restored.timer?.run)
        restored.checkpoint(0, next)
        restored.checkpoint(40_000, run)
        assertTrue(restored.haptics.isEmpty())
        assertNotNull(restored.strip).draw(true, false, { 0 }) { _, fraction, _ -> assertEquals(0.2f, fraction) }
        restored.checkpoint(4000, next)
        restored.checkpoint(4000, next)
        assertEquals(listOf("tick"), restored.haptics)
        restored.checkpoint(8000, next)
        restored.checkpoint(9000, next)
        assertNull(restored.strip)
        assertEquals(1, restored.exits)
        assertEquals(listOf(due to Input.Timeout(0)), restored.inputs.toList())
    }

    @Test fun ordinaryOptionsKeepTheirIndicesWhilePassAndBoundaryUseTimeout() {
        for (choice in listOf(0, 1, 2, null)) {
            val host = Host(saved)
            host.lifecycle(0)
            val timer = assertNotNull(host.timer)
            val run = timer.run
            val expected = if (choice == null) {
                assertTrue(timer.letTimePass(1, run))
                due to Input.Timeout(0)
            } else {
                assertTrue(timer.choose(39_999, run, choice))
                null to Input.Choose(0, choice)
            }
            host.closeIfFinished()
            assertFalse(timer.letTimePass(40_000, run))
            assertEquals(expected, host.inputs.single())
            assertNull(host.strip)
            assertEquals(1, host.exits)
            assertTrue(host.haptics.isEmpty())
        }
        val host = Host(saved)
        host.lifecycle(0)
        val timer = assertNotNull(host.timer)
        assertFalse(timer.choose(40_000, timer.run, 0))
        host.closeIfFinished()
        assertEquals(due to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    private val rows = listOf(OptionView(2, "A", true), OptionView(0, "B", false), OptionView(4, "C", false))

    private fun mountedHost(timed: Boolean = true) = Host(saved).apply {
        lifecycle(0)
        tray(header(), rows, "reply", timed = timed).retire()
    }

    private fun Host.projected(controls: SessionControls) =
        controls.project(playback.session.state.value, BottomRequest(room), room) { confirmed.add(it) }.tray

    @Test fun registeringAResumedOwnerKeepsItsFirstRenderedControls() {
        for (timed in listOf(false, true)) {
            val host = mountedHost(timed)
            val mount = ReplyMount()
            val controls = mount.render(host.playback)
            assertEquals(1, mount.lifecycle.count)
            val tray = assertNotNull(host.projected(controls))
            assertTrue(tray.pick(1, 0))
            assertSame(controls, mount.render(host.playback))
            if (timed) host.deliver(0)
            val actor = host.playback.session.actor
            assertEquals(listOf(Input.Choose(0, 0)), if (timed) actor.world.reads else actor.ordinary)
            assertTrue((if (timed) actor.ordinary else actor.world.reads).isEmpty())
            assertSame(tray.chosen, host.confirmed.single())
            mount.dispose()
            assertEquals(0, mount.lifecycle.count)
        }
    }

    @Test fun pauseAndResumeWithoutARenderRejectOnlyTheOldTapOnAnEqualSave() {
        val host = mountedHost()
        val mount = ReplyMount()
        val actor = host.playback.session.actor
        val frame = actor.state.value
        val binding = host.playback.deadline.value
        val before = mount.render(host.playback)
        val old = assertNotNull(host.projected(before))
        assertTrue(old.pick(1, 0))
        mount.lifecycle.emit(Lifecycle.Event.ON_PAUSE)
        actor.output.acknowledge(frame, 0, SaveHealth.OK)
        mount.lifecycle.emit(Lifecycle.Event.ON_RESUME)
        assertSame(frame, actor.state.value)
        assertEquals(frame, actor.output.current)
        assertSame(binding, host.playback.deadline.value)
        host.deliver(0)
        assertTrue(host.inputs.isEmpty())
        assertTrue(actor.world.reads.isEmpty())
        assertTrue(actor.ordinary.isEmpty())
        assertNull(host.projected(before))
        assertFalse(old.pick(1, 0))
        val fresh = mount.render(host.playback)
        assertNotSame(before, fresh)
        assertEquals(1, mount.lifecycle.count)
        assertTrue(assertNotNull(host.projected(fresh)).pick(1, 0))
        host.deliver(0)
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
        assertTrue(host.haptics.isEmpty())
        mount.dispose()
    }

    private fun Host.verifyBoundary(tray: OptionTray, at: Long) {
        val actor = playback.session.actor
        deliver(at)
        if (at < 40_000L) {
            assertEquals(null to Input.Choose(0, 0), inputs.single())
            assertEquals(Input.Choose(0, 0), actor.world.reads.single())
            assertSame(tray.chosen, confirmed.single())
        } else {
            assertEquals(due to Input.Timeout(0), inputs.single())
            assertTrue(actor.world.reads.isEmpty())
            assertTrue(confirmed.isEmpty())
        }
        assertTrue(actor.ordinary.isEmpty())
        assertTrue(haptics.isEmpty())
        assertEquals(1, exits)
    }

    @Test fun delayedCollectionCannotLeaveThePreviousTrayOnAnEqualFrame() {
        for (at in listOf(39_999L, 40_000L)) {
            val host = mountedHost()
            val mount = ReplyMount()
            val actor = host.playback.session.actor
            val frame = actor.state.value
            val before = mount.render(host.playback)
            val old = assertNotNull(host.projected(before))
            assertTrue(old.pick(1, 0))
            mount.delayCollection = true
            mount.lifecycle.emit(Lifecycle.Event.ON_PAUSE)
            actor.output.acknowledge(frame, 0, SaveHealth.OK)
            val pendingBar = host.queueBar(false)
            mount.lifecycle.emit(Lifecycle.Event.ON_RESUME)
            host.show(host.header()).retire()
            assertNull(pendingBar())
            assertSame(frame, actor.state.value)
            host.deliver(at)
            assertTrue(host.inputs.isEmpty())
            assertFalse(old.pick(1, at))
            assertNull(host.projected(before))
            val fresh = mount.render(host.playback)
            val tray = assertNotNull(host.projected(fresh))
            assertTrue(tray.pick(1, at))
            mount.delayCollection = false
            assertSame(fresh, mount.render(host.playback))
            assertEquals(1, mount.lifecycle.count)
            host.verifyBoundary(tray, at)
            mount.dispose()
            assertEquals(0, mount.lifecycle.count)
        }
    }

    @Test fun delayedPauseAndResumeRetireOrdinaryControlsWithoutASecondObserver() {
        val host = mountedHost(timed = false)
        val mount = ReplyMount()
        val before = mount.render(host.playback)
        val old = assertNotNull(host.projected(before))
        mount.delayCollection = true
        mount.lifecycle.emit(Lifecycle.Event.ON_PAUSE)
        val paused = mount.render(host.playback)
        assertNotSame(before, paused)
        assertNull(host.projected(paused))
        mount.lifecycle.emit(Lifecycle.Event.ON_RESUME)
        assertFalse(old.pick(1, 0))
        assertNull(host.projected(paused))
        val fresh = mount.render(host.playback)
        assertTrue(assertNotNull(host.projected(fresh)).pick(1, 0))
        mount.delayCollection = false
        assertSame(fresh, mount.render(host.playback))
        assertEquals(1, mount.lifecycle.count)
        assertEquals(Input.Choose(0, 0), host.playback.session.actor.ordinary.single())
        assertTrue(host.inputs.isEmpty())
        mount.dispose()
        assertEquals(0, mount.lifecycle.count)
    }

    @Test fun startingPausedAndRenderingWhilePausedNeverArmsAnOldVisit() {
        val host = mountedHost()
        val mount = ReplyMount(Lifecycle(Lifecycle.State.STARTED))
        repeat(2) {
            val paused = mount.render(host.playback)
            assertNull(host.projected(paused))
            mount.lifecycle.emit(Lifecycle.Event.ON_RESUME)
            assertNull(host.projected(paused))
            val ready = mount.render(host.playback)
            val tray = assertNotNull(host.projected(ready))
            mount.lifecycle.emit(Lifecycle.Event.ON_PAUSE)
            assertFalse(tray.pick(1, 0))
            assertNull(host.projected(ready))
        }
        assertEquals(1, mount.lifecycle.count)
        mount.dispose()
        assertEquals(0, mount.lifecycle.count)
        assertTrue(host.inputs.isEmpty())
    }

    @Test fun replacingAnOwnerDetachesTheOldObserverBeforeTheNewPress() {
        val host = mountedHost()
        val first = Lifecycle()
        val mount = ReplyMount(first)
        val prior = mount.render(host.playback)
        assertTrue(assertNotNull(host.projected(prior)).pick(1, 0))
        mount.lifecycle = Lifecycle()
        val current = mount.render(host.playback)
        assertNotSame(prior, current)
        assertEquals(0, first.count)
        assertEquals(1, mount.lifecycle.count)
        first.emit(Lifecycle.Event.ON_PAUSE)
        first.emit(Lifecycle.Event.ON_RESUME)
        host.deliver(0)
        assertTrue(host.inputs.isEmpty())
        assertNull(host.projected(prior))
        assertSame(current, mount.render(host.playback))
        assertTrue(assertNotNull(host.projected(current)).pick(1, 0))
        host.deliver(0)
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
        mount.dispose()
    }

    @Test fun replacementOnTheSameLifecycleRevokesThePreviousPlaybacksQueuedTap() {
        val mount = ReplyMount()
        val old = mountedHost()
        val previous = mount.render(old.playback)
        val tray = assertNotNull(old.projected(previous))
        assertTrue(tray.pick(1, 0))
        val next = mountedHost()
        val current = mount.render(next.playback)
        assertEquals(1, mount.lifecycle.count)
        old.deliver(39_999)
        assertTrue(old.inputs.isEmpty())
        assertTrue(old.playback.session.actor.world.reads.isEmpty())
        assertTrue(old.playback.session.actor.ordinary.isEmpty())
        assertTrue(old.confirmed.isEmpty())
        assertEquals(0, old.exits)
        assertFalse(tray.pick(1, 39_999))
        assertNull(old.projected(previous))
        assertTrue(assertNotNull(next.projected(current)).pick(1, 39_999))
        next.deliver(39_999)
        assertEquals(null to Input.Choose(0, 0), next.inputs.single())
        assertEquals(1, next.exits)
        mount.dispose()
        assertEquals(0, mount.lifecycle.count)
    }

    @Test fun oldFrameAndDeadlineInEitherOrderCannotDisplaceTheNewPlayback() {
        for (frameFirst in listOf(true, false)) {
            for (at in listOf(39_999L, 40_000L)) {
                val mount = ReplyMount()
                val old = mountedHost()
                val playback = old.playback
                mount.render(playback)
                mount.delayCollection = true
                playback.session.actor.output.offer(playback.session.state.value.copy(view = View()))
                old.show(old.header()).retire()
                val previous = mount.render(playback)
                val next = mountedHost()
                val oldTray = assertNotNull(old.projected(previous))
                assertTrue(oldTray.pick(1, 0))
                val current = mount.render(next.playback)
                val flows = listOf(playback.session.state, playback.deadline)
                for (flow in if (frameFirst) flows else flows.reversed()) {
                    mount.deliver(flow)
                    assertSame(current, mount.render(next.playback))
                    assertSame(next.playback.session.state.value, mount.observedFrame)
                    assertSame(next.playback.deadline.value, mount.observedDeadline)
                    assertEquals(1, mount.lifecycle.count)
                }
                old.deliver(at)
                assertTrue(old.inputs.isEmpty())
                assertFalse(oldTray.pick(1, at))
                val tray = current.project(mount.observedFrame, BottomRequest(next.room), next.room) {
                    next.confirmed.add(it)
                }.tray
                assertTrue(assertNotNull(tray).pick(1, at))
                next.verifyBoundary(tray, at)
                mount.dispose()
                assertEquals(0, mount.lifecycle.count)
            }
        }
    }

    @Test fun pausedReplacementReadsTheCommittedFrameOnItsFirstResumedRender() {
        verifyPausedReplacement(mountDuringSave = true)
    }

    @Test fun pausedReplacementDropsTheHeldReplyPublicationOnItsFirstResumedRender() {
        verifyPausedReplacement(mountDuringSave = false)
    }

    private fun verifyPausedReplacement(mountDuringSave: Boolean) {
        for (at in listOf(39_999L, 40_000L)) {
            val host = mountedHost()
            val mount = ReplyMount()
            val old = host.playback
            val actor = old.session.actor
            val shown = actor.state.value
            val previous = mount.render(old)
            val stale = assertNotNull(host.projected(previous))
            assertTrue(stale.pick(1, 0))
            val next = shown.copy(playback = shown.playback + 1)
            actor.output.beginRun(replacement = true)
            actor.output.offer(next, 0)
            assertSame(shown, actor.state.value)
            host.playback = ChatPlayback(old.session, next.playback)
            val playback = host.playback
            mount.delayCollection = true
            fun commitReplacement() {
                actor.output.acknowledge(next, 0, SaveHealth.OK)
                assertTrue(playback.owns(actor.state.value))
                assertFalse(old.owns(actor.state.value))
            }
            if (!mountDuringSave) {
                commitReplacement()
                val source = assertNotNull(host.strip)
                val run = assertNotNull(host.timer?.run)
                assertTrue(playback.holdReplies(playback.deadline.value, actor.state.value, source, run) { true })
                assertNull(host.projection())
            }
            mount.lifecycle.emit(Lifecycle.Event.ON_PAUSE)
            host.lifecycle(0, DeadlinePause.APP)
            val paused = mount.render(playback)
            assertSame(actor.state.value, mount.observedFrame)
            assertSame(playback.deadline.value, mount.observedDeadline)
            assertNull(host.projected(paused))
            assertEquals(1, mount.lifecycle.count)
            host.deliver(0)
            assertTrue(host.inputs.isEmpty())
            assertTrue(actor.world.reads.isEmpty())
            assertTrue(host.confirmed.isEmpty())
            assertEquals(0, host.exits)

            val lateFrame = mount.takeDelivery(actor.state)
            val lateDeadline = mount.takeDelivery(playback.deadline)
            if (mountDuringSave) commitReplacement()
            mount.lifecycle.emit(Lifecycle.Event.ON_RESUME)
            host.lifecycle(0)
            host.show(host.header()).retire()
            val fresh = mount.render(playback)
            assertNotSame(paused, fresh)
            assertSame(actor.state.value, mount.observedFrame)
            assertSame(playback.deadline.value, mount.observedDeadline)
            assertNull(host.projected(previous))
            assertNull(host.projected(paused))
            assertFalse(stale.pick(1, at))
            val tray = fresh.project(mount.observedFrame, BottomRequest(host.room), host.room) {
                host.confirmed.add(it)
            }.tray
            assertTrue(assertNotNull(tray).pick(1, at))
            val deliveries = listOf(lateFrame, lateDeadline)
            for (deliver in if (at == 39_999L) deliveries else deliveries.reversed()) {
                deliver()
                assertSame(fresh, mount.render(playback))
                assertSame(actor.state.value, mount.observedFrame)
                assertSame(playback.deadline.value, mount.observedDeadline)
                assertEquals(1, mount.lifecycle.count)
            }
            host.verifyBoundary(tray, at)
            mount.dispose()
            assertEquals(0, mount.lifecycle.count)
        }
    }

    @Test fun disposalAndReattachmentCannotRescueAQueuedTapAtExpiry() {
        val host = mountedHost()
        val mount = ReplyMount()
        val before = mount.render(host.playback)
        assertTrue(assertNotNull(host.projected(before)).pick(1, 0))
        mount.dispose()
        assertEquals(0, mount.lifecycle.count)
        val replacement = mount.render(host.playback)
        assertNull(host.projected(before))
        host.deliver(40_000)
        assertTrue(host.inputs.isEmpty())
        assertTrue(assertNotNull(host.projected(replacement)).pick(1, 40_000))
        host.deliver(40_000)
        assertEquals(due to Input.Timeout(0), host.inputs.single())
        assertTrue(host.confirmed.isEmpty())
        assertTrue(host.playback.session.actor.world.reads.isEmpty())
        assertEquals(1, host.exits)
        mount.dispose()
    }

    @Test fun aConfirmedManualZeroClosesOnceButDoesNotFlyAcrossVisits() {
        val host = mountedHost()
        val mount = ReplyMount()
        val tray = assertNotNull(host.projected(mount.render(host.playback)))
        assertTrue(tray.pick(1, 0))
        val confirm = host.dispatch(0)
        mount.lifecycle.emit(Lifecycle.Event.ON_PAUSE)
        mount.lifecycle.emit(Lifecycle.Event.ON_RESUME)
        confirm()
        assertNull(tray.chosen)
        assertTrue(host.confirmed.isEmpty())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
        assertTrue(host.haptics.isEmpty())
        mount.dispose()
    }

    @Test fun deferredTrayKeepsTheProjectedOrderAndConfirmsManualZeroOnce() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows, spoken = "reply")
        assertEquals(rows.map { it.label }, tray.options.map { it.label })
        assertEquals(listOf(false, true, true), tray.options.map { it.enabled })
        assertFalse(tray.pick(0, 1))
        assertTrue(tray.pick(1, 2))
        assertTrue(tray.options.none { it.enabled })
        assertFalse(tray.pick(2, 3))
        assertTrue(host.inputs.isEmpty())
        host.deliver(100)
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertFalse(tray.open)
        assertEquals(1, tray.chosen?.index)
        assertSame(tray.chosen, host.confirmed.single())
        assertNull(tray.flight(249, 1))
        assertEquals("reply", tray.flight(250, 1)?.text)
        assertNull(tray.flight(251, 2))
        assertEquals(1, host.exits)
    }

    @Test fun expiryOrExplicitPassNeverConfirmsThePendingManualZero() {
        for (pass in listOf(false, true)) {
            val host = Host(saved)
            host.lifecycle(0)
            val tray = host.tray(host.header(), rows, spoken = "reply")
            assertTrue(tray.pick(1, 39_998))
            if (pass) {
                val timer = assertNotNull(host.timer)
                assertTrue(timer.letTimePass(39_999, timer.run))
                host.closeIfFinished()
            }
            host.deliver(40_000)
            assertEquals(due to Input.Timeout(0), host.inputs.single())
            assertNull(tray.chosen)
            assertNull(tray.flight(50_000, 1))
            assertNull(host.strip)
            assertEquals(1, host.exits)
        }
    }

    @Test fun pauseNavigationAndSameVisitRestoreRevokeQueuedRepliesBeforeDispatch() {
        val host = Host(saved)
        host.lifecycle(0)
        val header = host.header()
        val paused = host.tray(header, rows)
        assertTrue(paused.pick(1, 1))
        host.lifecycle(2, DeadlinePause.APP)
        host.lifecycle(100)
        host.deliver(101)
        val moved = host.tray(header, rows)
        assertTrue(moved.pick(1, 102))
        val bar = assertNotNull(host.bar(false))
        host.deliver(103)
        val passive = host.tray(bar, rows)
        assertFalse(passive.pick(1, 104))
        val old = host.tray(host.header(), rows)
        assertTrue(old.pick(1, 106))
        host.restore(saved.occurrence)
        host.lifecycle(0)
        val next = host.tray(host.header(), rows)
        host.deliver(107)
        assertTrue(listOf(paused, moved, passive, old).all { it.open && it.chosen == null })
        assertTrue(host.inputs.isEmpty())
        assertEquals(0, host.exits)
        assertTrue(next.pick(2, 1))
        host.deliver(2)
        assertEquals(null to Input.Choose(0, 4), host.inputs.single())
        assertNull(assertNotNull(next.chosen).ready)
        assertEquals(1, host.exits)
    }

    @Test fun rejectedDeliveryReleasesTheTrayForALaterAttemptOnTheSameRun() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows)
        host.reject = true
        assertTrue(tray.pick(1, 0))
        host.deliver(0)
        assertNull(tray.chosen)
        assertEquals(listOf(false, true, true), tray.options.map { it.enabled })
        assertNotNull(host.strip)
        assertEquals(0, host.exits)
        host.reject = false
        assertTrue(tray.pick(2, 1))
        host.deliver(1)
        assertEquals(null to Input.Choose(0, 4), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun refusalThenBoundaryTimeoutClosesOnceWithoutConfirmingPhysicalZero() {
        val host = Host(saved)
        host.lifecycle(0)
        val source = assertNotNull(host.strip)
        val tray = host.tray(host.header(), rows, spoken = "reply")
        host.refuseInput = true
        assertTrue(tray.pick(1, 1))
        host.deliver(39_999)
        assertEquals(1L, host.current.wait?.remainingMs)
        assertTrue(host.slot.isPresented(source))
        assertTrue(host.inputs.isEmpty())
        assertEquals(0, host.exits)
        host.refuseInput = false
        assertTrue(tray.pick(1, 39_999))
        val acknowledge = host.dispatch(40_000)
        assertEquals(due to Input.Timeout(0), host.inputs.single())
        assertNull(host.current.wait)
        assertTrue(source.live)
        acknowledge()
        acknowledge()
        assertFalse(source.live)
        assertFalse(host.slot.isPresented(source))
        assertNull(tray.chosen)
        assertNull(tray.flight(50_000, 1))
        assertEquals(1, host.exits)
    }

    @Test fun refusedTimeoutSavesZeroAndStaleAcknowledgementCannotCloseTheRestoredOwner() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows)
        host.refuseInput = true
        assertTrue(tray.pick(1, 1))
        val refused = host.dispatch(40_000)
        assertEquals(0L, host.current.wait?.remainingMs)
        assertTrue(host.inputs.isEmpty())
        assertNotNull(host.strip)
        assertEquals(0, host.exits)
        host.restore(saved.occurrence)
        val next = assertNotNull(host.strip)
        host.lifecycle(0, DeadlinePause.APP)
        refused()
        assertSame(next, host.strip)
        assertNull(tray.chosen)
        host.refuseInput = false
        host.lifecycle(1)
        host.lifecycle(2)
        assertFalse(next.live)
        assertEquals(due to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun acceptedManualZeroCannotStartAFlightAfterNavigationBeforeAcknowledgement() {
        val host = Host(saved)
        host.lifecycle(0)
        val source = assertNotNull(host.strip)
        val tray = host.tray(host.header(), rows, spoken = "reply")
        assertTrue(tray.pick(1, 1))
        val acknowledge = host.dispatch(2)
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        val pending = assertNotNull(host.slot.route(source))
        acknowledge()
        assertNull(pending.present(1, 0, Site.QUESTION_BAR))
        assertNull(tray.chosen)
        assertNull(tray.flight(200, 1))
        assertFalse(source.live)
        assertEquals(1, host.exits)
    }

    @Test fun pausedAtExpiryKeepsAnEmptyLineUntilTheTimeoutCommits() {
        val host = Host(saved)
        host.lifecycle(0)
        val old = assertNotNull(host.timer?.run)
        host.lifecycle(40_000, DeadlinePause.SETTINGS)
        host.checkpoint(60_000, old)
        assertNotNull(host.strip).draw(true, true, { error("paused") }) { _, line, _ -> assertEquals(0f, line) }
        host.reject = true
        host.lifecycle(70_000)
        assertNotNull(host.strip)
        assertTrue(host.inputs.isEmpty())
        assertEquals(0, host.exits)
        host.reject = false
        host.lifecycle(70_001)
        assertNull(host.strip)
        assertEquals(due to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
        assertTrue(host.haptics.isEmpty())
    }

    @Test fun rejectedProgressCannotRequestAHaptic() {
        val host = Host(saved)
        host.lifecycle(0)
        val run = assertNotNull(host.timer?.run)
        host.reject = true
        host.checkpoint(32_000, run)
        assertTrue(host.haptics.isEmpty())
        host.reject = false
        host.checkpoint(32_001, run)
        assertEquals(listOf("tick"), host.haptics)
    }

    @Test fun reclaimingTheSameVisitRevokesOldDrawsActionsAndExits() {
        val host = Host(saved)
        host.lifecycle(0)
        val old = assertNotNull(host.timer)
        val run = assertNotNull(old.run)
        val first = assertNotNull(host.strip)
        host.checkpoint(32_000, run)
        host.restore(saved.occurrence)
        val next = assertNotNull(host.strip)
        assertNull(first.titleLabel)
        first.draw(true, false, { error("stale clock") }) { _, _, _ -> error("stale line") }
        host.slot.close(first) { error("stale exit") }
        assertFalse(old.choose(33_000, run, 0))
        assertFalse(old.letTimePass(33_000, run))
        host.lifecycle(10)
        val live = assertNotNull(host.timer?.run)
        host.checkpoint(50_000, run)
        host.checkpoint(10, live)
        assertEquals(listOf("tick"), host.haptics)
        assertSame(next, host.strip)
        host.checkpoint(4010, live)
        assertEquals(listOf("tick", "tick"), host.haptics)
        host.checkpoint(8010, live)
        assertEquals(listOf(due to Input.Timeout(0)), host.inputs.toList())
        assertEquals(1, host.exits)
    }

    @Test fun repeatedInteractionRoutesOnlyToTheVisibleVisitAndUnlockedBar() {
        val host = Host(saved)
        val old = assertNotNull(host.strip)
        host.current = saved.copy(occurrence = 2)
        host.restore(2)
        val view = assertNotNull(host.strip)
        assertNull(old.titleLabel)
        assertNull(host.slot.visible(1, 0))
        assertNull(host.slot.visible(2, 1))
        fun bar(prompt: String?, locked: Boolean) =
            host.slot.visible(2, QuestionBar.visible(prompt, "clock", locked)?.let { start.interaction })
        assertNull(bar("?", true))
        assertNull(bar(" ", false))
        assertNull(bar(null, false))
        assertSame(view, bar("?", false))
        host.restore(1)
        host.reject = true
        host.restore(2)
        assertSame(view, host.strip)
    }

    @Test fun restoredZeroWaitExitsOnlyAfterUnblockedCommit() {
        val host = Host(saved.copy(wait = start.copy(remainingMs = 0)))
        val view = assertNotNull(host.strip)
        host.lifecycle(1, DeadlinePause.CALL)
        host.reject = true
        host.lifecycle(2)
        assertSame(view, host.strip)
        assertEquals(0, host.exits)
        host.reject = false
        host.lifecycle(3)
        host.slot.close(view) { error("duplicate exit") }
        assertEquals(1, host.exits)
        assertNull(view.titleLabel)
        assertNull(host.strip)
        assertTrue(host.haptics.isEmpty())
    }

    @Test fun lockRevokesQueuedDrawsAndUnlockSharesTheSameTimer() {
        val host = Host(saved)
        host.lifecycle(0)
        val run = assertNotNull(host.timer?.run)
        val bar = assertNotNull(host.bar(false))
        bar.draw(false, {
            assertNull(host.bar(true))
            100L
        }) { _, _, _ -> error("locked") }
        bar.draw(false, { error("locked") }) { _, _, _ -> error("locked") }
        host.checkpoint(32_000, run)
        val resumed = assertNotNull(host.bar(false))
        assertSame(run, host.timer?.run)
        assertEquals(listOf(0.2f), buildList {
            resumed.draw(true, { 32_000 }) { _, line, _ -> add(line) }
        })
        host.checkpoint(40_000, run)
        resumed.draw(true, { error("expired") }) { _, _, _ -> error("expired") }
        assertEquals(1, host.exits)
        assertEquals(due to Input.Timeout(0), host.inputs.single())
    }

    @Test fun authoritativeRemovalDisposesSilentlyAndCannotReplayAnOldCallback() {
        val host = Host(saved)
        host.lifecycle(0)
        val old = assertNotNull(host.timer)
        val run = assertNotNull(old.run)
        val wait = assertNotNull(host.strip)
        val bar = assertNotNull(host.bar(false))
        host.current = host.current.copy(revision = host.current.revision + 1, wait = null)
        host.removeSource()
        host.removeSource()
        assertFalse(old.choose(1, run, 0))
        assertFalse(old.letTimePass(2, run))
        host.slot.close(wait) { error("late exit") }
        bar.draw(true, { error("removed") }) { _, _, _ -> error("removed") }
        assertNull(wait.titleLabel)
        assertNull(host.strip)
        assertTrue(host.inputs.isEmpty())
        assertEquals(0, host.exits)
    }

    @Test fun outOfOrderLockAndUnlockPublicationsCannotReviveOrHideTheTravellingBar() {
        val host = Host(saved)
        host.lifecycle(0)
        val run = assertNotNull(host.timer?.run)
        val oldUnlock = host.queueBar(false)
        assertNull(host.bar(true))
        assertNull(oldUnlock())
        val oldLock = host.queueBar(true)
        val bar = assertNotNull(host.bar(false))
        assertNull(oldLock())
        assertEquals(listOf(Site.QUESTION_BAR to 0.5f), buildList {
            bar.draw(false, { 20_000 }) { site, line, _ -> add(site to line) }
        })
        assertSame(run, host.timer?.run)
        host.checkpoint(32_000, run)
        assertEquals(listOf("tick"), host.haptics)
        host.checkpoint(40_000, run)
        assertEquals(due to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun sourceDisposalDropsQueuedRoutesAndTicksWithoutASecondExit() {
        val host = Host(saved)
        host.lifecycle(0)
        val run = assertNotNull(host.timer?.run)
        val wait = assertNotNull(host.strip)
        val pending = host.queueBar(false)
        wait.retire()
        assertNull(host.strip)
        assertNull(pending())
        assertNull(host.bar(false))
        host.checkpoint(32_000, run)
        assertTrue(host.haptics.isEmpty())
        host.checkpoint(40_000, run)
        assertEquals(due to Input.Timeout(0), host.inputs.single())
        assertEquals(0, host.exits)
    }

    @Test fun untimedProjectionPreservesPlayFromAndUsesTheSameConfirmedLine() {
        val host = Host(saved)
        val tray = host.tray(host.header(), rows, timed = false)
        assertTrue(tray.pick(1, 1))
        assertEquals(listOf(Input.Choose(0, 0)), host.playback.session.actor.ordinary)
        assertSame(tray.chosen, host.confirmed.single())
        assertEquals("plain", host.confirmed.single().ready?.text)
        assertTrue(host.inputs.isEmpty())
        assertEquals(0, host.exits)
    }

    @Test fun timedRejectsMismatchedPromptsAndChangedPublicationsWithoutFallingBack() {
        val host = Host(saved)
        host.lifecycle(0)
        val header = host.header()
        val wrong = host.tray(header, rows, prompt = 1)
        assertFalse(wrong.pick(1, 1))
        assertTrue(host.playback.session.actor.ordinary.isEmpty())
        val tray = host.tray(header, rows)
        assertTrue(tray.pick(1, 2))
        val state = host.playback.session.state
        host.playback.session.actor.output.offer(SessionState(state.value.interaction))
        host.deliver(3)
        assertNull(tray.chosen)
        assertFalse(tray.pick(1, 4))
        assertTrue(host.playback.session.actor.ordinary.isEmpty())
        assertTrue(host.confirmed.isEmpty())
        assertTrue(host.inputs.isEmpty())
    }

    @Test fun timedConfirmationUsesUiTimeAndIsSilentWhenTheHostIsNoLongerResumed() {
        for (visible in listOf(false, true)) {
            val host = Host(saved)
            host.lifecycle(0)
            val tray = host.tray(host.header(), rows, "line")
            assertTrue(tray.pick(1, 1))
            val acknowledge = host.dispatch(2)
            host.uiMs = 50
            host.resumed = visible
            acknowledge()
            acknowledge()
            assertEquals(1, host.exits)
            assertEquals(null to Input.Choose(0, 0), host.inputs.single())
            assertTrue(host.playback.session.actor.ordinary.isEmpty())
            if (visible) {
                assertSame(tray.chosen, host.confirmed.single())
                assertEquals(50L, tray.chosen?.chosenAtMs)
            } else {
                assertTrue(host.confirmed.isEmpty())
                assertNull(tray.chosen)
            }
        }
    }

    @Test fun supersededConfirmationCannotLaunchTheSendersFlightOrConsumeANewerPick() {
        val callbacks = mutableListOf<(ConfirmedReply?, Long) -> Unit>()
        val chosen = mutableListOf<ChosenLine>()
        val tray = OptionTray.deferred(ThreadId("room"), listOf(ReplyOption("A", null))) { _, _, done ->
            callbacks.add(done)
        }
        assertTrue(tray.pick(0, 0))
        callbacks[0](null, 1)
        assertTrue(tray.pick(0, 2))
        val reply = ConfirmedReply("line") { chosen.add(it) }
        callbacks[0](reply, 3)
        assertTrue(chosen.isEmpty())
        assertNull(tray.chosen)
        assertFalse(tray.pick(0, 4))
        callbacks[1](reply, 5)
        callbacks[1](reply, 6)
        assertSame(tray.chosen, chosen.single())
        assertEquals(5L, chosen.single().chosenAtMs)
    }

    @Test fun thePublisherCanHoldANewerStepWhileThePreviousChoiceRemainsVisible() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows, "old")
        val actor = host.playback.session.actor
        val visible = actor.state.value
        assertTrue(tray.pick(1, 0))
        val next = visible.copy(view = View())
        actor.output.offer(next, 1)
        assertSame(visible, actor.state.value)
        assertSame(next, actor.output.current)
        host.deliver(1)
        assertTrue(host.inputs.isEmpty())
        assertTrue(actor.world.reads.isEmpty())
        assertTrue(actor.ordinary.isEmpty())
        assertNull(tray.chosen)
        actor.output.acknowledge(next, 1, SaveHealth.OK)
        assertSame(next.view, actor.state.value.view)
        assertFalse(tray.pick(1, 2))
    }

    @Test fun cancellationReleasesOnePendingTapAndAClosedMailboxRejectsTheNext() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows)
        assertTrue(tray.pick(1, 0))
        host.mailbox.cancel()
        host.takeAcknowledgement()()
        assertTrue(tray.options[1].enabled)
        assertFalse(tray.pick(1, 1))
        assertTrue(tray.options[1].enabled)
        assertTrue(host.inputs.isEmpty())
        assertTrue(host.playback.session.actor.ordinary.isEmpty())
        assertEquals(0, host.exits)
    }

    @Test fun disposedTraysCannotPostOrRevealAndOnlyACommittedChoiceExits() {
        for (committed in listOf(false, true)) {
            val host = Host(saved)
            host.lifecycle(0)
            val tray = host.tray(host.header(), rows, "reply")
            assertTrue(tray.pick(1, 0))
            val ack = if (committed) host.dispatch(1) else null
            tray.retire()
            (ack ?: host.dispatch(1))()
            assertFalse(tray.pick(2, 2))
            assertFalse(tray.open)
            assertNull(tray.chosen)
            assertTrue(host.confirmed.isEmpty())
            val accepted = if (committed) listOf(Input.Choose(0, 0)) else emptyList()
            assertEquals(accepted, host.playback.session.actor.world.reads)
            assertEquals(accepted.size, host.inputs.size)
            assertEquals(accepted.size, host.exits)
        }
    }

    @Test fun pausedAndReplacedBindingsStayTimedEvenOnTheSameVisibleFrame() {
        val host = Host(saved)
        val header = host.header()
        val paused = host.tray(header, rows)
        assertFalse(paused.pick(1, 0))
        host.lifecycle(1)
        assertFalse(paused.pick(1, 1))
        assertTrue(host.playback.session.actor.ordinary.isEmpty())
        val original = host.tray(header, rows)
        assertTrue(original.pick(1, 2))
        val stream = host.playback.deadline
        val expected = stream.value
        val old = assertNotNull(expected.binding)
        assertTrue(host.playback.publishReplies(expected, old.frame, old.replies))
        host.deliver(3)
        assertTrue(host.inputs.isEmpty())
        assertFalse(original.pick(1, 4))
        assertTrue(host.playback.publishReplies(stream.value, old.frame, null))
        assertFalse(original.pick(1, 5))
        assertTrue(host.playback.session.actor.ordinary.isEmpty())
    }

    @Test fun currentDirectorFocusIsCheckedBeforeTheSerialChoice() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows, "reply")
        assertTrue(tray.pick(1, 0))
        val actor = host.playback.session.actor
        actor.loop.state.value = SessionState(InteractionView(0, rows, OpContext.InThread(ThreadId("other")))).director
        host.deliver(1)
        assertTrue(host.inputs.isEmpty())
        assertTrue(actor.world.reads.isEmpty())
        assertTrue(tray.options[1].enabled)
        actor.loop.state.value = actor.state.value.director
        assertTrue(tray.pick(1, 2))
        host.deliver(3)
        assertEquals(listOf(Input.Choose(0, 0)), actor.world.reads)
        assertSame(tray.chosen, host.confirmed.single())
    }

    @Test fun equalSaveAcknowledgementDoesNotFreezeAnUnchangedTray() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows, "reply")
        val actor = host.playback.session.actor
        val shown = actor.state.value
        assertTrue(tray.pick(1, 0))
        actor.output.acknowledge(shown, 0, SaveHealth.OK)
        assertSame(shown, actor.state.value)
        assertEquals(shown, actor.output.current)
        host.deliver(0)
        assertEquals(listOf(Input.Choose(0, 0)), actor.world.reads)
        assertSame(tray.chosen, host.confirmed.single())
        assertEquals(1, host.exits)
    }

    @Test fun readerRefusesEvenAnIdenticalPublicationHeldForAnEmptyReplacement() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows)
        val actor = host.playback.session.actor
        val shown = actor.state.value
        actor.withReader {
            actor.output.beginRun(replacement = true)
            actor.output.offer(shown, 0)
            assertSame(shown, actor.output.current)
            assertTrue(tray.pick(1, 0))
            host.takeAcknowledgement()()
            assertTrue(host.inputs.isEmpty())
            assertTrue(actor.world.reads.isEmpty())
            assertTrue(tray.options[1].enabled)
            actor.committed(actor.run, 0, shown, SaveHealth.OK)
            assertTrue(tray.pick(1, 0))
            host.takeAcknowledgement()()
            assertEquals(listOf(Input.Choose(0, 0)), actor.world.reads)
            assertEquals(1, host.exits)
        }
    }

    @Test fun readerSuppressesLateFailureAndRetiredRunWhileTheCurrentFailureRebinds() {
        val host = Host(saved)
        host.lifecycle(0)
        val header = host.header()
        val tray = host.tray(header, rows, "reply")
        val actor = host.playback.session.actor
        val initial = actor.state.value
        val failing = SaveHealth.FAILING(1)
        val writer = checkNotNull(actor.saving)
        actor.withReader {
            actor.committed(actor.run, 0, initial, failing)
            assertSame(initial, actor.state.value)
            writer.health = failing
            actor.committed(actor.run - 1, 0, initial, failing)
            assertSame(initial, actor.state.value)
            actor.committed(actor.run, 0, initial, failing)
            val warning = actor.state.value
            assertEquals(failing, warning.saveHealth)
            assertFalse(tray.pick(1, 0))
            val retry = host.show(header)
            host.refuseInput = true
            assertTrue(retry.pick(1, 0))
            host.takeAcknowledgement()()
            assertTrue(host.inputs.isEmpty())
            assertTrue(actor.world.reads.isEmpty())
            assertTrue(retry.options[1].enabled)
            writer.health = SaveHealth.OK
            actor.committed(actor.run, 0, warning, SaveHealth.OK)
            actor.committed(actor.run, 0, warning, failing)
            assertEquals(SaveHealth.OK, actor.state.value.saveHealth)
            assertFalse(retry.pick(1, 0))
            host.refuseInput = false
            val recovered = host.show(header)
            assertTrue(recovered.pick(1, 0))
            host.takeAcknowledgement()()
            assertSame(recovered.chosen, host.confirmed.single())
            assertEquals(listOf(Input.Choose(0, 0)), actor.world.reads)
            assertEquals(1, host.exits)
        }
    }

    @Test fun rejectedSaveAndPausedReplacementAtSameSampleKeepOnlyTheNewRun() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows, "reply")
        val playback = host.playback
        val publication = playback.deadline.value
        val first = assertNotNull(publication.binding)
        val actor = playback.session.actor
        actor.withReader {
            host.reject = true
            assertTrue(tray.pick(1, 0))
            val refused = host.takeAcknowledgement()
            val savedAtRefusal = host.current
            val oldOwner = host.timer
            host.restore(saved.occurrence)
            assertSame(oldOwner, host.timer)
            assertSame(savedAtRefusal, host.current)
            host.reject = false
            host.restore(saved.occurrence)
            val header = host.header()
            val paused = host.show(header)
            assertEquals(savedAtRefusal.wait, host.current.wait)
            assertEquals(savedAtRefusal.revision + 1, host.current.revision)
            assertFalse(playback.publishReplies(publication, first.frame, null))
            assertFalse(paused.pick(1, 0))
            refused()
            assertTrue(host.inputs.isEmpty())
            assertFalse(tray.pick(1, 0))
            assertEquals(0, host.exits)
            host.lifecycle(0)
            assertFalse(paused.pick(1, 0))
            val resumed = host.show(header)
            assertTrue(resumed.pick(1, 0))
            host.takeAcknowledgement()()
            assertEquals(null to Input.Choose(0, 0), host.inputs.single())
            assertSame(resumed.chosen, host.confirmed.single())
            assertTrue(actor.ordinary.isEmpty())
            assertTrue(host.haptics.isEmpty())
            assertEquals(1, host.exits)
        }
    }

    @Test fun playbackReplacementCannotRevealAnAlreadyCommittedReplyOrPublishOldControls() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows, "reply")
        val playback = host.playback
        val publication = playback.deadline.value
        val first = assertNotNull(publication.binding)
        val actor = playback.session.actor
        actor.withReader {
            assertTrue(tray.pick(1, 0))
            val confirmed = host.takeAcknowledgement()
            val next = first.frame.copy(playback = first.frame.playback + 1)
            actor.output.beginRun(replacement = true)
            actor.output.offer(next, 0)
            actor.committed(actor.run, 0, next, SaveHealth.OK)
            assertFalse(playback.owns(actor.state.value))
            assertFalse(playback.publishReplies(publication, first.frame, null))
            assertFalse(playback.publishReplies(publication, next, first.replies))
            assertSame(publication, playback.deadline.value)
            confirmed()
            assertNull(tray.chosen)
            assertTrue(host.confirmed.isEmpty())
            assertEquals(null to Input.Choose(0, 0), host.inputs.single())
            assertEquals(1, host.exits)
        }
    }

    @Test fun clearedBindingCannotBeRevivedByAPreviousOrdinaryPublication() {
        val host = Host(saved)
        host.lifecycle(0)
        val header = host.header()
        val initial = host.tray(header, rows, timed = false)
        val playback = host.playback
        val ordinary = playback.deadline.value
        val timed = host.show(header)
        val installed = playback.deadline.value
        val binding = assertNotNull(installed.binding)
        assertTrue(playback.publishReplies(installed, binding.frame, null))
        assertFalse(playback.publishReplies(ordinary, binding.frame, binding.replies))
        assertNull(playback.deadline.value.binding)
        assertFalse(initial.pick(1, 0))
        assertFalse(timed.pick(1, 0))
        assertTrue(playback.session.actor.ordinary.isEmpty())
        assertTrue(host.inputs.isEmpty())
    }

    @Test fun aProviderMustRejectARouteSupersededBeforePublication() {
        val host = Host(saved)
        host.lifecycle(0)
        val header = host.header()
        host.tray(header, rows)
        val playback = host.playback
        val current = playback.deadline.value
        val stale = assertNotNull(current.binding)
        val fresh = host.header()
        assertFalse(header.isMounted(assertNotNull(host.strip)))
        assertFalse(playback.publishReplies(current, stale.frame, stale.replies))
        assertSame(current, playback.deadline.value)
        assertTrue(fresh.isCurrent(assertNotNull(host.strip)))
        val retry = host.show(fresh)
        assertFalse(playback.retireReplies(current))
        assertTrue(retry.pick(1, 0))
        host.deliver(0)
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
    }

    @Test fun aRestartAtTheSameSampleRejectsBothPausedAndPreviousActiveBindings() {
        val host = Host(saved)
        val header = host.header()
        host.tray(header, rows)
        val playback = host.playback
        val paused = playback.deadline.value
        val suspended = assertNotNull(paused.binding)
        host.lifecycle(0)
        assertFalse(playback.publishReplies(paused, suspended.frame, suspended.replies))
        val old = host.show(header)
        val active = playback.deadline.value
        val running = assertNotNull(active.binding)
        val token = assertNotNull(host.timer?.run)
        host.lifecycle(0, DeadlinePause.APP)
        host.lifecycle(0)
        assertFalse(playback.publishReplies(active, running.frame, running.replies))
        assertFalse(playback.holdReplies(active, running.frame, assertNotNull(host.strip), token) { true })
        assertSame(active, playback.deadline.value)
        assertFalse(old.pick(1, 0))
        assertTrue(host.show(header).pick(1, 0))
        host.deliver(0)
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertTrue(playback.session.actor.ordinary.isEmpty())
    }

    @Test fun confirmationHidesOrdinaryAndTimedRowsUntilTheNewVisitPublishes() {
        for (timed in listOf(false, true)) {
            val host = Host(saved)
            host.lifecycle(0)
            val tray = host.tray(host.header(), rows, timed = timed)
            val playback = host.playback
            val previous = playback.deadline.value
            val frame = playback.session.state.value
            val source = assertNotNull(host.strip)
            val run = assertNotNull(host.timer?.run)
            assertFalse(playback.holdReplies(previous, frame, source, run) { false })
            assertSame(previous, playback.deadline.value)
            assertNull(host.bar(true))
            assertTrue(playback.holdReplies(previous, frame, source, run) { true })
            val held = playback.deadline.value
            assertNull(host.projection())
            assertFalse(tray.pick(1, 0))
            assertFalse(playback.publishReplies(previous, frame, null))
            assertFalse(playback.publishReplies(held, frame, null) { false })
            assertSame(held, playback.deadline.value)
            assertTrue(host.show(host.header()).pick(1, 0))
            host.deliver(0)
            assertEquals(null to Input.Choose(0, 0), host.inputs.single())
            assertTrue(playback.session.actor.ordinary.isEmpty())
            assertEquals(1, host.exits)
        }
    }

    @Test fun retirementWhileASaveIsHeldRevokesQueuedInputAndCannotReopenAfterCommit() {
        val host = Host(saved)
        host.lifecycle(0)
        val header = host.header()
        val tray = host.tray(header, rows)
        val playback = host.playback
        val actor = playback.session.actor
        val current = playback.deadline.value
        val shown = assertNotNull(current.binding)
        val next = shown.frame.copy(view = View())
        assertTrue(tray.pick(1, 0))
        actor.output.offer(next, 1)
        assertSame(shown.frame, actor.state.value)
        assertTrue(playback.retireReplies(current))
        assertFalse(header.isMounted(assertNotNull(host.strip)))
        assertFalse(playback.retireReplies(current))
        actor.output.acknowledge(next, 1, SaveHealth.OK)
        host.deliver(1)
        val retired = playback.deadline.value
        assertFalse(playback.publishReplies(retired, actor.state.value, null))
        assertFalse(playback.retireReplies(retired))
        assertNull(host.projection())
        assertNull(tray.chosen)
        assertFalse(tray.pick(1, 2))
        assertTrue(host.inputs.isEmpty())
        assertTrue(actor.world.reads.isEmpty())
        assertTrue(actor.ordinary.isEmpty())
        assertEquals(0, host.exits)
    }

    @Test fun departureBeforeDispatchRevokesTheVisitEvenWhenAlreadyResumedAgain() {
        for (resumed in listOf(false, true)) {
            val host = Host(saved)
            host.lifecycle(0)
            val header = host.header()
            val tray = host.tray(header, rows)
            assertTrue(tray.pick(1, 0))
            host.foreground = Any()
            host.resumed = resumed
            host.deliver(0)
            assertNull(tray.chosen)
            assertFalse(tray.pick(1, 0))
            assertTrue(host.inputs.isEmpty())
            assertTrue(host.playback.session.actor.world.reads.isEmpty())
            assertTrue(host.playback.session.actor.ordinary.isEmpty())
            host.resumed = true
            assertTrue(host.show(header).pick(1, 0))
            host.deliver(0)
            assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        }
    }

    @Test fun aFreshForegroundAtAcknowledgementCannotRevealAPreviousVisit() {
        val host = Host(saved)
        host.lifecycle(0)
        host.tray(host.header(), rows, spoken = "reply")
        val playback = host.playback
        val current = playback.deadline.value
        val shown = assertNotNull(current.binding)
        val visit = host.foreground
        assertTrue(playback.publishReplies(current, shown.frame, shown.replies) { host.foreground === visit })
        val tray = assertNotNull(host.projection())
        assertTrue(tray.pick(1, 0))
        val confirm = host.dispatch(0)
        host.foreground = Any()
        assertNull(host.projection())
        confirm()
        assertNull(tray.chosen)
        assertTrue(host.confirmed.isEmpty())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun refusedPausedPublicationRevokesAQueuedPressBeforeTheLocalObserverRuns() {
        for (at in listOf(39_999L, 40_000L)) {
            val host = mountedHost()
            val mount = ReplyMount()
            val playback = host.playback
            val previous = playback.deadline.value
            val binding = assertNotNull(previous.binding)
            val visit = Any()
            val foreground = MutableStateFlow<Any?>(visit)
            val resumed = { foreground.value === visit }
            assertTrue(playback.publishReplies(previous, binding.frame, binding.replies, resumed))
            val shown = playback.deadline.value
            val controls = mount.render(playback)
            val old = assertNotNull(host.projected(controls))
            assertTrue(old.pick(1, 0))

            // The provider loses foreground before the tray observer and timer see the pause.
            foreground.value = null
            assertFalse(playback.publishReplies(shown, binding.frame, binding.replies, resumed))
            val next = Any()
            foreground.value = next
            assertFalse(playback.publishReplies(shown, binding.frame, binding.replies, resumed))
            assertSame(shown, playback.deadline.value)
            assertNull(host.projected(controls))
            val refused = host.dispatch(at)
            assertTrue(host.inputs.isEmpty())
            assertTrue(playback.session.actor.world.reads.isEmpty())
            assertEquals(start, host.current.wait)

            assertTrue(playback.publishReplies(shown, binding.frame, binding.replies) { foreground.value === next })
            val fresh = assertNotNull(host.projected(controls))
            assertTrue(fresh.pick(1, at))
            refused()
            assertNull(old.chosen)
            assertFalse(old.pick(1, at))
            assertFalse(fresh.pick(1, at))
            assertEquals(0, host.exits)
            host.verifyBoundary(fresh, at)
            mount.dispose()
            assertEquals(0, mount.lifecycle.count)
        }
    }

    @Test fun staleSaveFailureAfterSuccessfulPublicationKeepsTheFreshTimedTray() {
        val host = mountedHost()
        val playback = host.playback
        val actor = playback.session.actor
        val writer = assertNotNull(actor.saving)
        val before = actor.state.value
        val failed = SaveHealth.FAILING(1)
        actor.withReader {
            writer.health = failed
            actor.committed(actor.run, 0, before, failed)
            val warning = actor.state.value
            assertEquals(failed, warning.saveHealth)
            val stale = host.show(host.header())
            writer.health = SaveHealth.OK
            actor.committed(actor.run, 0, warning, SaveHealth.OK)
            val recovered = actor.state.value
            assertEquals(SaveHealth.OK, recovered.saveHealth)
            val fresh = host.show(host.header())
            val publication = playback.deadline.value
            actor.committed(actor.run, 0, warning, failed)
            assertSame(recovered, actor.state.value)
            assertSame(publication, playback.deadline.value)
            assertFalse(stale.pick(1, 0))
            assertTrue(fresh.pick(1, 0))
            host.takeAcknowledgement()()
            assertEquals(null to Input.Choose(0, 0), host.inputs.single())
            assertEquals(Input.Choose(0, 0), actor.world.reads.single())
            assertSame(fresh.chosen, host.confirmed.single())
            assertTrue(actor.ordinary.isEmpty())
            assertTrue(host.haptics.isEmpty())
            assertEquals(1, host.exits)
        }
    }

    @Test fun aCollectorCanRejectTheJustPublishedHoldWithoutRestoringOldOrdinaryControls() {
        val host = Host(saved)
        host.lifecycle(0)
        val tray = host.tray(host.header(), rows, timed = false)
        val playback = host.playback
        val previous = playback.deadline.value
        val frame = playback.session.state.value
        val run = assertNotNull(host.timer?.run)
        val source = assertNotNull(host.strip)
        assertNull(host.bar(true))
        runBlocking {
            val observer = launch(Dispatchers.Unconfined) {
                playback.deadline.first { it !== previous }
                assertNull(host.projection())
                host.lifecycle(0, DeadlinePause.APP)
                host.lifecycle(0)
            }
            assertFalse(playback.holdReplies(previous, frame, source, run) { true })
            observer.join()
        }
        assertFalse(tray.pick(1, 0))
        assertNull(host.projection())
        assertFalse(run === host.timer?.run)
        assertTrue(host.show(host.header()).pick(1, 0))
        host.deliver(0)
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertTrue(playback.session.actor.ordinary.isEmpty())
    }

    @Test fun aSynchronousReplacementSurvivesRefusalOfTheOriginalPublication() {
        val host = Host(saved)
        host.lifecycle(0)
        val header = host.header()
        host.tray(header, rows)
        val playback = host.playback
        val previous = playback.deadline.value
        val first = assertNotNull(previous.binding)
        lateinit var replacement: OptionTray
        runBlocking {
            val observer = launch(Dispatchers.Unconfined) {
                playback.deadline.first { it !== previous }
                replacement = host.show(host.header())
            }
            assertFalse(playback.publishReplies(previous, first.frame, first.replies))
            observer.join()
        }
        header.dispose()
        assertTrue(replacement.pick(1, 0))
        host.deliver(0)
        assertSame(replacement.chosen, host.confirmed.single())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun aChangedFrameDuringValidationCannotReceiveThePreparedRows() {
        val host = Host(saved)
        host.lifecycle(0)
        host.tray(host.header(), rows)
        val playback = host.playback
        val previous = playback.deadline.value
        val shown = assertNotNull(previous.binding)
        assertFalse(playback.publishReplies(previous, shown.frame, shown.replies) {
            playback.session.actor.output.offer(shown.frame.copy(view = View()))
            true
        })
        assertSame(previous, playback.deadline.value)
        assertTrue(host.inputs.isEmpty())
        assertTrue(playback.session.actor.ordinary.isEmpty())
    }
}
