package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineProfile
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineStore
import studio.engine.director.DeadlineTimer
import studio.engine.director.DeadlineTurn
import studio.engine.director.RevealedWorld
import studio.engine.director.applyDeadline
import studio.engine.director.openDeadline
import studio.engine.director.replayDeadline
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.Item
import studio.engine.world.Pending
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SayMeta

internal class DeadlineReplayTest {
    private val now = StoryInstant(300)
    private val close = now + 20
    private val item = Item.Bubble(1, now, ContactId("sender"), Body.Text("x"), SayMeta())
    private val world = World(
        cast = Cast(emptyList(), emptyList()),
        threads = mapOf(ThreadId("live") to ThreadState(listOf(item))),
        clock = now,
        seq = 1,
        pending = Pending(interaction = 0),
    )
    private val view = RevealedWorld(world, 1)
    private val wait = assertNotNull(view.openDeadline(DeadlineProfile { it * 2 }, 0, close))
    private val prefix = Journal().append(Input.Choose(0, 1))
    private val due = DeadlineSave(7, 5, wait.copy(remainingMs = 0))
    private val timeout = Input.Timeout(0)
    private val recorded = prefix.append(timeout)

    @Test fun restoredTimerCommitsATimeoutAndReplaysTheSameClockExactlyOnce() {
        val pack = EpisodePack()
        var accepted: DeadlineTurn? = null
        var checkpoint: DeadlineSave? = null
        val store = object : DeadlineStore {
            override var current = DeadlineSave(7, 0, wait)
            override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
                if (current != expected) return false
                if (input != null) {
                    assertNull(accepted)
                    accepted = view.applyDeadline(pack, prefix, expected, at, input) ?: return false
                    checkpoint = expected
                }
                current = next
                return true
            }
        }
        val first = assertNotNull(DeadlineTimer.restore(7, store))
        first.lifecycle(0, emptySet())
        val stale = first.run
        first.lifecycle(20_000, setOf(DeadlinePause.APP))
        val timer = assertNotNull(DeadlineTimer.restore(7, store))
        assertEquals(20_000L, timer.lifecycle(0, emptySet())?.remainingMs)
        assertFalse(first.letTimePass(40_000, stale))
        timer.tick(20_000, timer.run)
        val turn = assertNotNull(accepted)
        assertEquals(close, turn.step.world.clock)
        assertEquals(recorded, turn.journal)
        assertNull(DeadlineTimer.restore(7, store))
        val copy = RevealedWorld(world.copy(), 1)
        assertEquals(turn, copy.replayDeadline(pack, prefix, turn.journal, assertNotNull(checkpoint), 7, 1))
        assertEquals(now, world.clock)
    }

    @Test fun timeoutOptionZeroAndSkipHaveDifferentEffectsAndTheSameInputKind() {
        for (option in listOf(null, 0, 1)) {
            val pack = EpisodePack(option = option)
            val turn = assertNotNull(view.applyDeadline(pack, prefix, due, close, timeout))
            assertEquals(listOfNotNull(option), turn.step.world.picks)
            assertEquals(if (option == null) 1 else 0, turn.step.world.skipped)
            assertEquals(recorded, turn.journal)
            assertEquals(turn, view.replayDeadline(pack, prefix, recorded, due, 7, 1))
        }
    }

    @Test fun manualZeroPreservesTheMinuteAndDoesNotUseTheTimeoutOption() {
        val pack = EpisodePack(option = 1)
        val saved = due.copy(wait = wait)
        val choice = Input.Choose(0, 0)
        val turn = assertNotNull(view.applyDeadline(pack, prefix, saved, null, choice))
        assertEquals(listOf(0), turn.step.world.picks)
        assertEquals(now, turn.step.world.clock)
        assertEquals(prefix.append(choice), turn.journal)
        assertEquals(turn, view.replayDeadline(pack, prefix, turn.journal, saved, 7, 1))
        assertNull(view.replayDeadline(pack, prefix, turn.journal, due, 7, 1))
    }

    @Test fun replayRejectsMissingAndDisplacedInputsAndStaleVisits() {
        val pack = EpisodePack()
        assertNull(view.replayDeadline(pack, prefix, recorded, due, 6, 1))
        assertNull(view.replayDeadline(pack, prefix, recorded, due, 7, 0))
        assertNull(view.replayDeadline(pack, prefix, prefix, due, 7, 1))
        assertNull(view.replayDeadline(pack, Journal().append(timeout), recorded, due, 7, 1))
        assertNull(view.replayDeadline(pack, prefix, prefix.append(Input.Timeout(1)), due, 7, 1))
        assertNull(view.replayDeadline(pack, prefix, recorded, due.copy(wait = wait), 7, 1))
        assertNull(RevealedWorld(world, 0).replayDeadline(pack, prefix, recorded, due, 7, 1))
    }

    @Test fun rejectedVmInputsAndFaultsNeverPublishThePreparedClock() {
        for (pack in listOf(EpisodePack(null), EpisodePack(0), EpisodePack(option = 2), EpisodePack(fault = true))) {
            assertNull(view.applyDeadline(pack, prefix, due, close, timeout))
            assertNull(view.replayDeadline(pack, prefix, recorded, due, 7, 1))
        }
        assertNull(view.applyDeadline(EpisodePack(), prefix, due.copy(wait = wait), null, Input.Choose(0, 2)))
        assertEquals(now, world.clock)
        assertEquals(1, prefix.inputs.size)
    }

    @Test fun secondsOnlyReplayNeverAdvancesTheStoryClock() {
        val fixed = due.copy(wait = wait.copy(closesAt = null, remainingMs = 0))
        val turn = assertNotNull(view.replayDeadline(EpisodePack(), prefix, recorded, fixed, 7, 1))
        assertEquals(now, turn.step.world.clock)
        assertEquals(1, turn.step.world.skipped)
    }
}
