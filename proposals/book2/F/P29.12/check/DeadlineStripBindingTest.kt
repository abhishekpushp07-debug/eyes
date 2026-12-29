package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.chat.live.DeadlineStrip
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineProfile
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineStore
import studio.engine.director.DeadlineTimer
import studio.engine.vm.Input
import studio.kernel.StoryInstant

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
        val timer = DeadlineTimer.restore(current.occurrence, this)
        var strip = timer?.snapshot?.let { DeadlineStrip(it.totalMs, it.remainingMs, it.closesAt) }

        override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
            if (current != expected || reject) return false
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

        fun closeIfFinished() {
            val view = strip ?: return
            if (timer?.snapshot == null) {
                strip = null
                view.retire { exits++ }
            }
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
}
