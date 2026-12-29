package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.apps.chat.composer.ConfirmedReply
import studio.apps.chat.composer.OptionTray
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.live.DeadlineSlot
import studio.apps.chat.live.DeadlineStrip
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineProfile
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineStore
import studio.engine.director.DeadlineTimer
import studio.engine.query.OptionView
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

        private val mailbox = ArrayDeque<(Long) -> () -> Unit>()

        fun tray(surface: DeadlineSlot.Surface, rows: List<OptionView>, spoken: String? = null): OptionTray {
            val source = checkNotNull(mounted)
            val owner = checkNotNull(timer)
            val run = owner.run
            val options = rows.toList()
            val labels = options.map { ReplyOption(it.label, spokenLine = null, enabled = !it.tried) }
            return OptionTray.deferred(ThreadId("room"), labels) { position, _, done ->
                mailbox.addLast { ms ->
                    val accepted = surface.reply(source, run, options[position]) { token, index ->
                        owner.choose(ms, token, index)
                    }
                    val closed = owner.snapshot == null
                    fun acknowledge() {
                        val reveal = surface.acknowledge(source, accepted, closed) { exits++ }
                        done(if (reveal) ConfirmedReply(spoken) else null, ms)
                    }
                    ::acknowledge
                }
                true
            }
        }

        fun dispatch(ms: Long) = mailbox.removeFirst()(ms)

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
        assertTrue(passive.pick(1, 104))
        host.deliver(105)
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
}
