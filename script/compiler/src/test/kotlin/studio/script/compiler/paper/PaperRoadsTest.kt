package studio.script.compiler.paper

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.shown
import studio.script.compiler.check.Fact
import studio.script.compiler.check.SeasonInput
import studio.script.model.ContactKind
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals

/** The papers of a question lie before him on every road, or the writer hears where they come from. */
@Suppress("MagicNumber") // Lines of a synthetic title.
internal class PaperRoadsTest {
    /** Paper `slip` comes before the question of the first evening, `list` the day after, `note` only on one road. */
    private fun title() =
        WrittenTitle()
            .write(
                "files.toml",
                "[[folder]]\nid = \"desk\"\nname = \"Desk\"\n" +
                    listOf("slip" to "P02", "list" to "P05", "note" to "P09").joinToString("") { (id, pin) ->
                        file(id, pin)
                    } + file("board", "always"),
            ).change("seasons/s1/e3.story", PORTER to "% IF QUIET | He says more\n$PORTER\n% END")

    @Test
    fun oneRightPaperOnTheTableIsEnough() {
        assertEquals(emptyList(), asked(CASE, setOf("board")))
        assertEquals(emptyList(), asked(CASE, setOf("board"), setOf("slip")))
        assertEquals(emptyList(), asked(CASE, setOf("list", "slip")))
        assertEquals(emptyList(), asked(LAST, setOf("list")))
    }

    @Test
    fun aPaperThatComesLaterOrNeverIsNamed() {
        assertEquals(
            listOf("x:1 $BEFORE file(list), $COMES e2 line 7."),
            asked(CASE, setOf("board"), setOf("list")),
        )
        assertEquals(
            listOf("x:1 $BEFORE a right answer, $COMES nowhere."),
            asked(CASE, setOf("board"), emptySet()),
        )
        assertEquals(listOf("x:1 $BEFORE file(slip), $COMES e1 line 17."), asked(REPLY, setOf("slip")))
    }

    @Test
    fun aPaperOfOneRoadIsMissedOnTheOther() {
        val other = "For example: e1 line 12 > Say: \"Did you ask the others too?\""
        assertEquals(listOf("x:1 $BEFORE file(note), $COMES e3 line 17. $other"), asked(LAST, setOf("note")))
    }

    @Test
    fun anOfferHeMayPassByIsNoPaperInHand() {
        val offer = "\n[[pin]]\nid = \"P02\"\ngrant = \"manual\"\nsource = \"scene\"\n"
        val offered = title().change("seasons/s1/e1.bind.toml", "\"lacks(2)\"]" to "\"lacks(2)\"]$offer")
        val told = "$BEFORE file(slip), $COMES e1 line 17. For example: e1 line 17 > P02 left lying"
        assertEquals(listOf("x:1 $told"), asked(CASE, setOf("slip"), title = offered))
    }

    /** [question] is the day and the number of the question on that day. */
    private fun asked(
        question: Pair<Int, Int>,
        vararg needs: Set<String>,
        title: WrittenTitle = title(),
    ): List<String> {
        val (day, number) = question
        val season = title.season()
        val input = SeasonInput(title.source, season.tree, season.episodes)
        val pack = season.episodes.first { it.pack.header.episode == day }.pack
        val pc = pack.ops.indices.filter { pack.ops[it] is Op.Ask }[number]
        val me =
            title.source.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val papers = needs.map { files -> files.map { Target.File(AssetId(it)) }.toSet() }
        val found = PaperRoads(input, me).problems(SourceRef("x", 1), Fact.Passed(day, pc), papers)
        return found.map(Problem::shown)
    }

    private fun file(
        id: String,
        gate: String,
    ) = "[[file]]\nid = \"$id\"\nfolder = \"desk\"\nname = \"$id\"\nkind = \"document\"\n" +
        "date = \"03 Mar 2031\"\ndoc = \"$id\"\nvisibleFrom = \"$gate\"\n"

    private companion object {
        val REPLY = 1 to 0
        val CASE = 1 to 1
        val LAST = 3 to 1
        const val PORTER = "+ P09 | What the porter said | Key 3 went to somebody who smelled of oil."
        const val BEFORE = "This is asked before he has"
        const val COMES = "and nothing else helps him. It comes at"
    }
}
