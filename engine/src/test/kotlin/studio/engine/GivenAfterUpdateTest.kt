package studio.engine

import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.vm.given
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** An update may accept more things than before. What the player answered last week stays what it was. */
internal class GivenAfterUpdateTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val alpha = Target.Message(thread.id, "alpha")
    private val beta = Target.Message(thread.id, "beta")
    private val gamma = Target.Message(thread.id, "gamma")
    private val wall = Target.Thread(ThreadId("elsewhere"))
    private val before = pack(listOf(wall, alpha), listOf(beta, gamma))
    private val handed = Input.Submit(FIRST, Target.Message(thread.id, "gamma three"))

    @Test
    fun oneMoreThingInAnEarlierOptionMovesNoAnswer() {
        val after = pack(listOf(wall, alpha, Target.Thread(ThreadId("new"))), listOf(beta, gamma))
        assertEquals(before.header.structureHash, after.header.structureHash)
        assertAnswer(gamma, after)
    }

    /** The thing is gone. That he chose the second option is still true, so the story goes the same way. */
    @Test
    fun aThingThatWasTakenOutLeavesTheOption() {
        assertAnswer(null, pack(listOf(wall, alpha), listOf(beta)))
    }

    /** Journals of the first book count through all options. */
    @Test
    fun anOldNumberIsReadAsItWasWritten() {
        val world = replay(before, Journal().append(Input.Submit(FIRST, LAST)))
        assertEquals(SECOND, settled(world))
        assertEquals(gamma, world.given(before, FIRST))
    }

    /** A save from before this rule holds what he gave and not what took it. */
    @Test
    fun aRawAnswerOfAnOlderSaveStillOpens() {
        for (raw in listOf(gamma, Target.Message(thread.id, "gamma three"))) {
            assertEquals(gamma, replay(before, Journal().append(Input.Submit(FIRST, raw))).given(before, FIRST))
        }
        val world = replay(before, Journal().append(Input.Submit(FIRST, wall)))
        assertEquals(wall, world.given(before, FIRST))
    }

    private fun assertAnswer(
        expected: Target?,
        after: EpisodePack,
    ) {
        val waiting = start(before)
        val step = assertNotNull(Vm.apply(before, waiting, handed).getOrNull())
        val journal = Journal().append(handed, waiting, step)
        val result = assertNotNull(step.world.result)
        val saved = CurrentEpisode(waiting.episode, "", "", journal = journal)
        val codes = ReplayCodes(fixture.first, before, result).record(saved)
        val finished = ReplayCodes(fixture.first, after, result.copy(replay = codes)).journal()
        for ((name, inputs) in listOf("running" to journal, "finished" to finished)) {
            val world = replay(after, inputs)
            assertEquals(SECOND, settled(world), name)
            assertEquals(expected, world.given(after, FIRST), name)
            assertEquals(result.attempts, assertNotNull(world.result).attempts, name)
        }
    }

    private fun settled(world: World) =
        world.pending
            .attempt(FIRST)
            .settled

    private fun start(pack: EpisodePack) = Vm.run(pack, World.start(fixture.first, pack)).world

    private fun replay(
        pack: EpisodePack,
        journal: Journal,
    ): World =
        journal.inputs.fold(start(pack)) { world, input ->
            assertNotNull(Vm.applyRecorded(pack, world, input).getOrNull(), "$input").world
        }

    private fun pack(vararg accepted: List<Target>): EpisodePack {
        val options = accepted.mapIndexed { number, targets -> OptionDef("Option $number", targets = targets) }
        val question = InteractionDef(Presentation.TOOL, "exhibit", Resolution.COMMIT, "Which?", null, options)
        val lines = listOf("alpha one", "beta two", "gamma three").map { Op.Say(thread.members.last(), Body.Text(it)) }
        val ops = listOf(Op.Enter(OpContext.InThread(thread.id))) + lines + Op.Ask(FIRST) + Op.Lock("End", true)
        return EpisodePack(fixture.second.header, ops, listOf(question)).withHashes()
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val LAST = 3
    }
}
