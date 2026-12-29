package studio.engine.vm

import studio.engine.EngineFixture
import studio.engine.paper.Desk
import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.story.Clause
import studio.script.model.story.Statement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class ComposedReplyTest {
    private val words = listOf(Clause("not", "Not"), Clause("her", "her"), Clause("today", "today"))
    private val reply = Desk.form.copy(kind = Statement.Kind.REPLY, clauses = words, rules = emptyList(), paper = null)

    private fun mine(text: String) = Op.Say(Desk.player, Body.Text(text))

    private fun anything(
        label: String,
        vararg reaction: Op,
        result: ChoiceResult = ChoiceResult.RIGHT,
        picked: String = "opened",
        targets: List<Target> = listOf(ClauseTarget(listOf(picked), ClauseTerms())),
    ) = OptionDef(label, result = result, targets = targets, outcome = reaction.toList())

    private val answered =
        Desk.episode(reply, listOf(anything("Not her.", mine("Not her."), mine("Ask me tomorrow."), picked = "not")))

    private fun EngineFixture.play(vararg inputs: Input): Pair<World, Journal> {
        var world = Vm.run(second, World.start(first, second)).world
        var journal = Journal()
        for (input in inputs) {
            val step = assertNotNull(Vm.apply(second, world, input).getOrNull(), "$input")
            journal = journal.append(input, world, step)
            world = step.world
        }
        return world to journal
    }

    private fun page(vararg picked: String) = Input.Submit(ASK, ClauseTarget(picked.toList()))

    /** Without the old messages of the practice title. */
    private fun World.texts() =
        threads.values
            .flatMap { it.items }
            .filter { it.seq > NONE }
            .filterIsInstance<Item.Bubble>()
            .mapNotNull { (it.body as? Body.Text)?.text }

    @Test
    fun theMessageHasHisWordsInHisOrder() {
        val (world) = answered.play(page("today", "not", "her"))
        assertEquals(listOf("Sit down.", "today Not her.", "Ask me tomorrow.", "You may go."), world.texts())
    }

    @Test
    fun theOptionListKeepsTheWritersWords() {
        val (world) = answered.play(Input.Choose(ASK, FIRST))
        assertEquals(listOf("Sit down.", "Not her.", "Ask me tomorrow.", "You may go."), world.texts())
    }

    @Test
    fun aRestoredAndAFinishedEpisodeSayTheSame() {
        val (world, journal) = answered.play(page("her", "today"))
        val result = assertNotNull(world.result)
        val current = CurrentEpisode(world.episode, "", "", journal = journal)
        val codes = ReplayCodes(answered.first, answered.second, result).record(current)
        val again = ReplayCodes(answered.first, answered.second, result.copy(replay = codes)).journal()
        assertEquals(world, answered.play(*journal.inputs.toTypedArray()).first)
        assertEquals(world.texts(), answered.play(*again.inputs.toTypedArray()).first.texts())
        assertEquals("her today.", world.texts()[SECOND])
    }

    @Test
    fun theSameFaultMeetsHisNextAnswerAndThenTheLastOneAgain() {
        val needsDeed = listOf(ClauseTarget(listOf("opened"), ClauseTerms(listOf(listOf("opened")))))
        val desk =
            Desk.episode(
                options =
                    listOf(
                        anything("With it", Desk.says("Thank you."), targets = needsDeed),
                        anything("Once", Desk.says("And?"), result = ChoiceResult.WRONG),
                        anything("Twice", Desk.says("I asked you."), result = ChoiceResult.WRONG),
                    ),
            )
        val route = listOf(page("tuesday"), page("monday"), page("monday", "knew"), page("monday", "opened"))
        val (world, journal) = desk.play(*route.toTypedArray())
        val officer = listOf("Sit down.", "And?", "I asked you.", "I asked you.", "Thank you.", "You may go.")
        assertEquals(officer, world.texts())
        val answers = world.pending.attempt(ASK).answers
        assertEquals(listOf(SECOND, THIRD, THIRD, FIRST), answers.map { it.option })
        assertEquals(route.map { it.target }, answers.map { it.given })
        val rows =
            world.threads.values
                .flatMap { it.items }
                .filter { it.seq > NONE && it is Item.Bubble }
        assertEquals(
            officer.drop(SECOND).dropLast(SECOND),
            answers.map { given ->
                rows.first { it.seq >= given.seq }.words()
            },
        )
        val result = assertNotNull(world.result)
        val codes =
            ReplayCodes(
                desk.first,
                desk.second,
                result,
            ).record(CurrentEpisode(world.episode, "", "", journal = journal))
        val again = ReplayCodes(desk.first, desk.second, result.copy(replay = codes)).journal()
        assertEquals<List<Input>>(route, again.inputs)
    }

    private fun Item.words() = ((this as? Item.Bubble)?.body as? Body.Text)?.text

    private companion object {
        const val ASK = 0
        const val NONE = 0
        const val FIRST = 0
        const val SECOND = 1
        const val THIRD = 2
    }
}
