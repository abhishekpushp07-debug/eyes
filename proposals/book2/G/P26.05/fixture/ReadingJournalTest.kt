package studio.engine.vm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import studio.engine.world.Attempt
import studio.engine.world.Pending
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Nothing as NoAnswer
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

internal class ReadingJournalTest {
    private val before = World(Pending(mapOf(3 to Attempt(setOf(2)))))
    private val accepted = Step(World(Pending(mapOf(3 to Attempt(setOf(2, 0)))), 1), listOf(7))
    private val prior = Journal().append(Input.Send)
    private val phrase = Phrase(Target.Message(ThreadId("room"), "sample"), "sample")
    private val answer = Input.Submit(3, Target.Against(ClaimId("a"),
        Target.Sequence(listOf(SetOf(listOf(phrase, Details(phrase.of)))))))
    private val replay = EpisodePack { world, input ->
        assertSame(before, world)
        assertEquals(Input.Choose(3, 0), input)
        Outcome.Ok(accepted)
    }
    private val unused = EpisodePack { _, _ -> error("no unambiguous reference") }

    @Test fun nestedSelectionRetainsOnlyTheReplayableReference() {
        val saved = requireNotNull(prior.appendReading(replay, before, answer, accepted))
        assertEquals(listOf<Input>(Input.Send, Input.Choose(3, 0)), saved.inputs)
        assertEquals(listOf<Input>(Input.Send), prior.inputs)
    }

    @Test fun actionAndExplicitNothingAreNotSkips() {
        for (input in listOf(Input.Act(Details(phrase.of)), Input.Submit(3, NoAnswer))) {
            assertEquals(Input.Choose(3, 0), prior.appendReading(replay, before, input, accepted)?.inputs?.last())
        }
        assertNull(prior.appendReading(unused, before, Input.Send, accepted))
    }

    @Test fun unchangedWorldIsIgnoredAndMissingEvidenceCannotLeakText() {
        assertSame(prior, prior.appendReading(unused, before, answer, Step(before, emptyList())))
        assertNull(prior.appendReading(unused, before, answer, Step(before, listOf(1))))
        assertNull(prior.appendReading(unused, before, answer, Step(before, emptyList(), visited = listOf(1))))
        assertNull(prior.appendReading(unused, before, answer, accepted.copy(world = before.copy(score = 1))))
        assertNull(prior.appendReading(unused, before, answer.copy(interaction = 8), accepted))
    }

    @Test fun multipleNewChoicesAreNeverResolvedByIterationOrder() {
        for (attempts in listOf(mapOf(3 to Attempt(setOf(0, 1))),
            mapOf(3 to Attempt(setOf(0)), 4 to Attempt(setOf(1))))) {
            assertNull(prior.appendReading(unused, before, Input.Act(phrase), Step(World(Pending(attempts)), emptyList())))
        }
    }

    @Test fun replayMustReproduceEffectsAndWorld() {
        assertNull(prior.appendReading(replay, before, answer, accepted.copy(emits = emptyList())))
        assertNull(prior.appendReading(replay, before, answer, accepted.copy(block = 1)))
        assertNull(prior.appendReading(replay, before, answer, accepted.copy(visited = listOf(3))))
        assertNull(prior.appendReading(replay, before, answer, accepted.copy(world = accepted.world.copy(score = 2))))
        assertNull(prior.appendReading(EpisodePack { _, _ -> Outcome.Err(emptyList()) }, before, answer, accepted))
    }
}
