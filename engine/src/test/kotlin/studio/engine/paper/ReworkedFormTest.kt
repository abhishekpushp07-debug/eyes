package studio.engine.paper

import studio.engine.EngineFixture
import studio.engine.director.RevealedWorld
import studio.engine.paper.Desk.page
import studio.engine.paper.Desk.play
import studio.engine.vm.Input
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.OptionDef
import studio.script.model.story.Clause
import studio.script.model.story.Statement
import studio.script.model.story.rewrittenPapers
import kotlin.test.Test
import kotlin.test.assertEquals

/** An update may touch the form he signed. It is named to the writer exactly when somebody would find his paper changed. */
internal class ReworkedFormTest {
    /** Two days with another line between them, so the order of the table can be felt. */
    private val form =
        Desk.form.run {
            val byId = clauses.associateBy { it.id }
            copy(clauses = listOf("tuesday", "opened", "monday", "knew").map(byId::getValue))
        }
    private val before = pack(form)

    private fun pack(
        form: Statement,
        vararg example: String = arrayOf("tuesday", "opened"),
    ): EngineFixture =
        Desk.episode(form, listOf(OptionDef("Page", targets = listOf(ClauseTarget(example.toList(), ClauseTerms())))))

    /** Every page there is, and the one of somebody who signs from the list of options. */
    private val inputs: List<Input> =
        form.clauses
            .map { it.id }
            .fold(listOf(emptyList<String>())) { pages, id -> pages.flatMap { listOf(it, it + id, it + "~$id") } }
            .filter { it.isNotEmpty() && ("tuesday" !in it || "monday" !in it) }
            .map { page(*it.toTypedArray()) } + Input.Choose(ASK, FIRST)

    private fun EngineFixture.papers() =
        inputs.map { input ->
            val world = play(input).first
            RevealedWorld(world, world.seq, second).signedStatements().map { paper ->
                paper.title to paper.lines.map { it.text to it.struck }
            }
        }

    private fun clauses(edit: (Clause) -> Clause?) = form.copy(clauses = form.clauses.mapNotNull(edit))

    private fun touching(
        id: String,
        edit: (Clause) -> Clause,
    ) = clauses { if (it.id == id) edit(it) else it }

    private val noon = Clause("noon", "It was noon.")
    private val early = Clause("early", "I had it early.", slot = "day")

    @Test
    fun anUpdateIsNamedExactlyWhenSomebodyWouldFindHisPaperChanged() {
        val signed = before.papers()
        val updates =
            listOf(
                pack(form) to emptyList(),
                pack(form.copy(rules = emptyList())) to emptyList(),
                pack(form.copy(clauses = listOf(noon) + form.clauses)) to emptyList(),
                pack(clauses { it.copy(says = emptyList()) }) to emptyList(),
                pack(clauses { it.copy(retired = true) }) to emptyList(),
                pack(touching("tuesday") { it.copy(retired = true) }) to emptyList(),
                pack(touching("opened") { it.copy(text = "I shut the box.") }) to listOf("first.opened"),
                pack(clauses { clause -> clause.takeIf { it.id != "knew" } }) to listOf("first.knew"),
                pack(touching("monday") { it.copy(slot = null) }) to listOf("first"),
                pack(form.copy(clauses = form.clauses.reversed())) to listOf("first"),
                pack(form.copy(clauses = form.clauses.sortedBy { it.id != "opened" })) to listOf("first"),
                pack(form.copy(clauses = listOf(early) + form.clauses.drop(ONE) + form.clauses.first())) to emptyList(),
                pack(touching("knew") { it.copy(slot = "end") }) to emptyList(),
                pack(form.copy(kind = Statement.Kind.REPLY)) to listOf("first"),
                pack(form.copy(pen = false)) to listOf("first"),
                pack(form.copy(paper = form.paper?.copy(title = "Other"))) to listOf("first"),
                pack(form.copy(paper = null)) to listOf("first"),
                pack(form, "monday", "opened") to listOf("first"),
            )
        updates.forEachIndexed { number, (update, named) ->
            assertEquals(named, before.second.rewrittenPapers(update.second), "update $number")
            assertEquals(named.isEmpty(), signed == update.papers(), "the papers themselves after update $number")
        }
    }

    @Test
    fun whatNobodySignedIsNotNamed() {
        val reply = form.copy(paper = null)
        val other = reply.copy(clauses = reply.clauses.map { it.copy(text = it.text + "!") })
        assertEquals(emptyList(), pack(reply).second.rewrittenPapers(pack(other).second), "a message is no paper")
        val options =
            before.second.interactions
                .single()
                .options + OptionDef("One more")
        assertEquals(
            emptyList(),
            before.second.rewrittenPapers(Desk.episode(form, options).second),
            "nobody has taken it yet",
        )
    }

    private companion object {
        const val ASK = 0
        const val FIRST = 0
        const val ONE = 1
    }
}
