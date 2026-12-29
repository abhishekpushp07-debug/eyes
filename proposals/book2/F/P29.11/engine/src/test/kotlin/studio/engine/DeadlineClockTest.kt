package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineProfile
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineStore
import studio.engine.director.DeadlineTimer
import studio.engine.director.RevealedWorld
import studio.engine.director.beforeDeadlineInput
import studio.engine.director.openDeadline
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.Pending
import studio.engine.world.Status
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.SayMeta

internal class DeadlineClockTest {
    private val profile = DeadlineProfile { it * 2 }
    private val now = StoryInstant(1430)
    private val due = now + 20
    private val live = ThreadId("live")
    private val archive = ThreadId("archive")

    private fun item(seq: Int, at: StoryInstant?, dated: Boolean = false) =
        Item.Bubble(seq, at, ContactId("sender"), Body.Text("x"), SayMeta(dated = dated))

    private val world = World(
        cast = Cast(emptyList(), listOf(ThreadDef(archive, "archive", ThreadKind.ARCHIVE, "A", AppId("chat")))),
        threads = mapOf(
            live to ThreadState(listOf(item(0, now + 90), item(1, now), item(2, now + 15, dated = true))),
            archive to ThreadState(listOf(item(3, now + 80))),
        ),
        clock = now,
        seq = 3,
        pending = Pending(interaction = 0),
    )
    private val view = RevealedWorld(world, world.seq)
    private val wait = assertNotNull(view.openDeadline(profile, 0, due))

    @Test fun onlyVisibleLiveTimesSetTheBudget() {
        assertEquals(now, view.storyClock)
        assertEquals(40_000L, wait.totalMs)
        val next = world.copy(timelines = mapOf(OpContext.InScene to listOf(item(4, now + 5))), seq = 4)
        assertNull(RevealedWorld(next, 3).openDeadline(profile, 0, due))
        assertEquals(60_000L, assertNotNull(RevealedWorld(next, 4).openDeadline(profile, 0, due, 2.0)).totalMs)
        assertNull(view.openDeadline(profile, 1, due))
        assertNull(view.openDeadline(profile, 0, null))
    }

    @Test fun noVisibleMinuteSupportsOnlyARealTimeFuse() {
        val seeds = world.copy(threads = mapOf(live to ThreadState(listOf(item(0, now)))), seq = 0, clock = null)
        val first = RevealedWorld(seeds, 0)
        assertNull(first.openDeadline(profile, 0, due, seconds = 3))
        assertNull(first.openDeadline(profile, 0, null, seconds = 0))
        val fuse = assertNotNull(first.openDeadline(profile, 0, null, seconds = 3))
        assertEquals(3_000L, fuse.totalMs)
        assertSame(seeds, first.beforeDeadlineInput(fuse.copy(remainingMs = 0), null, Input.Timeout(0)))
    }

    @Test fun candidateRejectsPrematureWrongOrUnrelatedInputs() {
        val zero = wait.copy(remainingMs = 0)
        assertNull(view.beforeDeadlineInput(wait, due, Input.Timeout(0)))
        assertNull(view.beforeDeadlineInput(zero, null, Input.Timeout(0)))
        assertNull(view.beforeDeadlineInput(zero, due + 1, Input.Timeout(0)))
        assertNull(view.beforeDeadlineInput(zero, due, Input.Timeout(1)))
        assertNull(view.beforeDeadlineInput(wait, null, Input.Send))
        assertNull(view.beforeDeadlineInput(wait, due, Input.Choose(0, 0)))
        assertNull(view.beforeDeadlineInput(zero, null, Input.Choose(0, 0)))
        assertNull(view.beforeDeadlineInput(wait, null, Input.Choose(0, -1)))
        assertNull(view.beforeDeadlineInput(wait, null, Input.Choose(1, 0)))
        assertSame(world, view.beforeDeadlineInput(wait, null, Input.Choose(0, 0)))
    }

    @Test fun staleRewoundOrClosedQuestionsNeverMoveTheClock() {
        val zero = wait.copy(remainingMs = 0)
        for (other in listOf(
            world.copy(pending = Pending()), world.copy(pending = Pending(1)),
            world.copy(status = Status.ENDED), world.copy(status = Status.FAULTED), world.copy(clock = due + 1),
        )) {
            val stale = RevealedWorld(other, other.seq)
            assertNull(stale.openDeadline(profile, 0, due))
            assertNull(stale.beforeDeadlineInput(zero, due, Input.Timeout(0)))
        }
        assertNull(RevealedWorld(world, 1).beforeDeadlineInput(zero, due, Input.Timeout(0)))
        assertEquals(now, world.clock)
    }

    @Test fun successfulTimeoutMovesOnlyTheCandidateAndAnchorsTheNextBudget() {
        val advanced = assertNotNull(view.beforeDeadlineInput(wait.copy(remainingMs = 0), due, Input.Timeout(0)))
        assertEquals(world.copy(clock = due), advanced)
        assertEquals(now, world.clock)
        val next = RevealedWorld(advanced, advanced.seq)
        assertNull(next.beforeDeadlineInput(wait, null, Input.Choose(0, 0)))
        assertEquals(40_000L, assertNotNull(next.openDeadline(profile, 0, due + 20)).totalMs)
        assertEquals(0L, assertNotNull(next.openDeadline(profile, 0, due, seconds = 3)).remainingMs)
    }

    @Test fun restoredTimerPublishesOnlyAnAcceptedWorldAndInputTogether() {
        var accepted: Pair<World, Input>? = null
        var refuse = true
        val store = object : DeadlineStore {
            override var current = DeadlineSave(4, 0, wait)
            override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
                if (current != expected) return false
                if (input != null) {
                    val before = view.beforeDeadlineInput(assertNotNull(expected.wait), at, input) ?: return false
                    if (refuse) return false
                    assertNull(accepted)
                    accepted = before to input
                }
                current = next
                return true
            }
        }
        val timer = assertNotNull(DeadlineTimer.restore(4, store))
        timer.lifecycle(0, emptySet())
        val old = timer.run
        timer.lifecycle(20_000, setOf(DeadlinePause.CALL))
        val resumed = assertNotNull(DeadlineTimer.restore(4, store))
        assertEquals(20_000L, resumed.lifecycle(3_620_000, emptySet())?.remainingMs)
        val run = resumed.run
        assertFalse(timer.letTimePass(3_620_001, old))
        resumed.tick(3_640_000, run)
        assertNull(accepted)
        assertEquals(now, world.clock)
        assertEquals(0L, store.current.wait?.remainingMs)
        refuse = false
        val retry = assertNotNull(DeadlineTimer.restore(4, store))
        retry.lifecycle(0, setOf(DeadlinePause.APP))
        assertNull(accepted)
        retry.lifecycle(1, emptySet())
        retry.lifecycle(2, emptySet())
        assertEquals(world.copy(clock = due) to Input.Timeout(0), accepted)
        assertNull(store.current.wait)
    }
}
