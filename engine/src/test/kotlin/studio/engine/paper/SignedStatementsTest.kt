package studio.engine.paper

import studio.engine.EngineFixture
import studio.engine.director.RevealedWorld
import studio.engine.paper.Desk.andThen
import studio.engine.paper.Desk.kept
import studio.engine.paper.Desk.page
import studio.engine.paper.Desk.play
import studio.engine.paper.Desk.replay
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class SignedStatementsTest {
    private val asked =
        StoryInstant(
            assertNotNull(StoryDate.parse("29 Feb 2028").getOrNull()),
            assertNotNull(StoryClock.parse("23:58").getOrNull()),
        )
    private val taken = StoryInstant(asked.epochMinute + MINUTES)
    private val form =
        Desk.form.copy(
            paper = Desk.form.paper?.copy(head = listOf("Quay Street"), foot = listOf("Read by him")),
        )
    private val desk =
        Desk.episode(
            form,
            listOf(
                OptionDef(
                    "With the deed",
                    targets = listOf(ClauseTarget(listOf("tuesday", "opened"), ClauseTerms(listOf(listOf("opened"))))),
                    outcome = listOf(Desk.says("Thank you.")),
                ),
                OptionDef(
                    "Without it",
                    result = ChoiceResult.WRONG,
                    targets = listOf(ClauseTarget(listOf("tuesday"))),
                    outcome = listOf(Desk.says("And what did you do?", taken)),
                ),
            ),
            asked,
        )
    private val route = arrayOf(page("tuesday"), page("~tuesday", "monday"), page("~tuesday", "monday", "opened"))

    private fun EngineFixture.papers(
        world: World,
        revealed: Int = world.seq,
    ) = RevealedWorld(world, revealed, second).signedStatements()

    private fun WrittenPaper.words() = lines.map { Triple(it.text, it.struck, it.says.toList()) }

    @Test
    fun twoRefusalsAndOneSignatureAreOnePaper() {
        val paper = desk.papers(desk.play(*route).first).single()
        val expected =
            listOf(
                Triple("Quay Street", false, emptyList()),
                Triple("On Tuesday I had the key.", true, listOf("day")),
                Triple("On Monday I had the key.", false, listOf("day")),
                Triple("I opened the box.", false, listOf("deed")),
                Triple("Read by him", false, emptyList()),
            )
        assertEquals(expected, paper.words())
        assertEquals(taken, paper.signed?.at)
        assertEquals(form.paper?.by, paper.signed?.by)
        assertEquals(WrittenPaper.Kind.STATEMENT to "Statement", paper.kind to paper.title)
    }

    @Test
    fun aRestoredAndAFinishedEpisodeHoldTheSamePaper() {
        val played = desk.play(*route)
        val live = desk.papers(played.first).single()
        for (journal in listOf(played.second, desk.kept(played))) {
            val again = desk.papers(desk.replay(journal)).single()
            assertEquals(live.words(), again.words())
            assertEquals(live.signed?.at, again.signed?.at)
        }
    }

    @Test
    fun aPagePushedBackIsNoPaper() {
        assertTrue(desk.papers(desk.play().first).isEmpty())
        assertTrue(desk.papers(desk.play(page("tuesday")).first).isEmpty())
    }

    @Test
    fun nobodyHasThePaperBeforeTheAnswerToItIsSeen() {
        val (before) = desk.play(page("tuesday"))
        val (world) = desk.play(page("tuesday"), page("tuesday", "opened"))
        assertTrue(desk.papers(world, before.seq).isEmpty())
        assertEquals(ONE, desk.papers(world, before.seq.inc()).size)
    }

    private val other = form.copy(at = Desk.next, paper = form.paper?.copy(id = AssetId("second")))

    private fun anything(vararg reaction: Op) =
        OptionDef(
            "Any",
            targets = listOf(ClauseTarget(listOf("opened"), ClauseTerms())),
            outcome = reaction.toList(),
        )

    @Test
    fun everySheetKeepsItsMinuteAndTheNewestLiesOnTop() {
        val thanks = listOf(anything(Desk.says("Thank you.", taken)))
        val evening = Desk.episode(form, thanks, asked).andThen(other, anything())
        val (world) = evening.play(page("opened"), Input.Submit(ONE, ClauseTarget(listOf("opened"))))
        val sheets = evening.papers(world).map { it.id.value to it.signed?.at }
        assertEquals(listOf("second" to taken, "form" to asked), sheets)
        val laid =
            listOf(FIRST, ONE).map {
                evening.second
                    .statement(it)
                    ?.paper
                    ?.id
                    ?.value
            }
        assertEquals(listOf("form", "second"), laid, "each question opens its own form")
    }

    /** Where the title hides what he chose, the next question stands there at once and no row comes. Nothing to wait for. */
    @Test
    fun aSignatureThatNobodyAnswersIsAPaperToo() {
        val evening = Desk.episode(form, listOf(anything())).andThen(other, anything())
        val (title, pack) = evening
        val before = Vm.run(pack, World.start(title, pack).copy(showActions = false)).world
        val world = assertNotNull(Vm.apply(pack, before, page("opened")).getOrNull()).world
        assertEquals(before.seq, world.seq)
        assertEquals(form.paper?.id, evening.papers(world).single().id)
    }

    @Test
    fun whoeverTakesTheOptionSignsTheWritersExample() {
        val paper = desk.papers(desk.play(Input.Choose(FIRST, FIRST)).first).single()
        val his = listOf("On Tuesday I had the key.", "I opened the box.")
        assertEquals(his, paper.lines.filter { it.by != null }.map { it.text })
        assertEquals(asked, paper.signed?.at)
    }

    @Test
    fun aReplyIsAMessageAndNoPaper() {
        val reply = Desk.episode(form.copy(paper = null))
        assertTrue(reply.papers(reply.play(page("tuesday", "opened")).first).isEmpty())
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val MINUTES = 5
    }
}
