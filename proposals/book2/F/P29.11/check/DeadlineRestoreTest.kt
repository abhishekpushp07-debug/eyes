package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.DeadlineCheckpoint
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.director.DeadlineStore
import studio.engine.director.DirectorSnapshot
import studio.engine.director.restoreDeadline
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Restored
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.world.Carry
import studio.engine.world.Cursor
import studio.engine.world.Pending
import studio.engine.world.World
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

internal class DeadlineRestoreTest : DeadlineStore {
    private val world = World(
        cast = Cast(emptyList(), emptyList()),
        threads = emptyMap(),
        cursor = Cursor(1),
        pending = Pending(interaction = 0),
    )
    private val question = Step(world, emptyList(), Block.NeedsChoice(0))
    private val fields = mapOf("deadline" to JsonPrimitive(20))
    private val pack = EpisodePack(
        ops = listOf(Op.Ask(1), Op.Ask(0)),
        direction = mapOf("choice.1" to fields),
    )
    private val episode = CurrentEpisode(
        world.episode, "content", "structure", seed = 7,
        journal = Journal().append(Input.Choose(1, 0)), opIndex = 1,
    )
    private val file = SaveFile(episode.key.title, 1, current = episode)
    private val restored = Restored(pack, file, episode.carry, 7, question, episode.director)
    private val save = DeadlineSave(3, 8, DeadlineState(0, 40_000, 13_250, null))
    private val checkpoint = DeadlineCheckpoint(episode, save)
    override var current = save

    override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
        if (current != expected) return false
        current = next
        return true
    }

    @Test fun claimUsesSavedAllowanceAndPartialWaitExactlyOnce() {
        val timer = assertNotNull(restored.restoreDeadline(checkpoint, this))
        assertEquals(13_250L, timer.lifecycle(3_600_000, emptySet())?.remainingMs)
        assertEquals(save.copy(revision = 9), current)
        assertNull(restored.restoreDeadline(checkpoint, this))
        assertEquals(9L, current.revision)
    }

    @Test fun sameLengthJournalAndDifferentCarryOrSeedCannotClaimTheWait() {
        val changed = episode.copy(journal = Journal().append(Input.Choose(1, 1)))
        assertNull(restored.copy(file = file.copy(current = changed)).restoreDeadline(checkpoint, this))
        assertNull(restored.copy(file = null).restoreDeadline(checkpoint, this))
        assertNull(restored.copy(carry = Carry(1)).restoreDeadline(checkpoint, this))
        assertNull(restored.copy(seed = 8).restoreDeadline(checkpoint, this))
        assertEquals(save, current)
    }

    @Test fun requirePositiveSecondsOnTheActualAskInstruction() {
        for (direction in listOf(
            mapOf("choice.0" to fields),
            mapOf("choice.1" to mapOf("deadline" to JsonPrimitive(0))),
            mapOf("choice.1" to mapOf("deadline" to JsonPrimitive(-1))),
            mapOf("choice.1" to mapOf("deadline" to "06:00")),
        )) {
            assertNull(restored.copy(pack = pack.copy(direction = direction)).restoreDeadline(checkpoint, this))
        }
        assertEquals(save, current)
    }

    @Test fun changedPackOrWrongReplayPointDoesNotClaim() {
        val header = pack.header
        val changes = listOf(header.copy(contentHash = "x"), header.copy(structureHash = "x"), header.copy(episode = 2))
        for (changed in changes) {
            assertNull(restored.copy(pack = pack.copy(header = changed)).restoreDeadline(checkpoint, this))
        }
        assertNull(restored.copy(point = DirectorSnapshot(ended = true)).restoreDeadline(checkpoint, this))
        assertNull(restored.copy(point = null).restoreDeadline(checkpoint, this))
        assertNull(restored.copy(step = question.copy(block = Block.NeedsSend)).restoreDeadline(checkpoint, this))
        val other = world.copy(cursor = Cursor(0))
        assertNull(restored.copy(step = question.copy(world = other)).restoreDeadline(checkpoint, this))
        assertEquals(save, current)
    }

    @Test fun aStoryCloseNeedsAVisibleMinuteAndAFreshOwner() {
        current = save.copy(wait = save.wait?.copy(closesAt = StoryInstant(20)))
        assertNull(restored.restoreDeadline(checkpoint.copy(save = current), this))
        current = save.copy(occurrence = 4)
        assertNull(restored.restoreDeadline(checkpoint, this))
        assertEquals(4L, current.occurrence)
    }
}
