package studio.engine.vm

import studio.engine.paper.Desk
import studio.engine.paper.Desk.kept
import studio.engine.paper.Desk.page
import studio.engine.paper.Desk.play
import studio.engine.paper.Desk.replay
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
    fun onlyHisOwnFirstLineOfAReplyIsHis() {
        val signed = Desk.episode(options = listOf(anything("Signed", mine("I signed it."))))
        assertEquals(listOf("Sit down.", "I signed it.", "You may go."), signed.play(page("opened")).first.texts())
        val asked = Desk.episode(reply, listOf(anything("Her", Desk.says("Who?"), mine("Her."), picked = "her")))
        assertEquals(listOf("Sit down.", "Who?", "Her.", "You may go."), asked.play(page("her")).first.texts())
    }

    @Test
    fun hisWordsCloseAsTheExampleDoes() {
        for (sign in listOf(".", "!", "?", "?!", "\u2026", "\u0964", "")) {
            val desk = Desk.episode(reply, listOf(anything("Not her", mine("Not her$sign"), picked = "not")))
            assertEquals("today$sign", desk.play(page("today")).first.texts()[SECOND])
        }
    }

    @Test
    fun theOptionListKeepsTheWritersWords() {
        val (world) = answered.play(Input.Choose(ASK, FIRST))
        assertEquals(listOf("Sit down.", "Not her.", "Ask me tomorrow.", "You may go."), world.texts())
    }

    @Test
    fun aRestoredAndAFinishedEpisodeSayTheSame() {
        val (world, journal) = answered.play(page("her", "today"))
        val again = answered.kept(world to journal)
        assertEquals(world, answered.replay(journal))
        assertEquals(world.texts(), answered.replay(again).texts())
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
        val taken = listOf(SECOND, THIRD, THIRD, FIRST)
        assertEquals<List<Input>>(
            route.zip(taken) { page, option -> page.copy(option = option) },
            desk.kept(world to journal).inputs,
        )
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
