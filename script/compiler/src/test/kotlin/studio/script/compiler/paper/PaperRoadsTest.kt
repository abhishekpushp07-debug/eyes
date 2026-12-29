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
internal class PaperRoadsTest {
    /** Paper `slip` comes before the question of the first evening, `list` the day after, `note` only on one road. */
    private val title =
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
        assertEquals(emptyList(), asked(FIRST_DAY, setOf("board")))
        assertEquals(emptyList(), asked(FIRST_DAY, setOf("board"), setOf("slip")))
        assertEquals(emptyList(), asked(FIRST_DAY, setOf("list", "slip")))
        assertEquals(emptyList(), asked(LAST_DAY, setOf("list")))
    }

    @Test
    fun aPaperThatComesLaterOrNeverIsNamed() {
        assertEquals(
            listOf("x:1 $BEFORE file(list), $COMES e2 line 7."),
            asked(FIRST_DAY, setOf("board"), setOf("list")),
        )
        assertEquals(
            listOf("x:1 $BEFORE a right answer, $COMES nowhere."),
            asked(FIRST_DAY, setOf("board"), emptySet()),
        )
    }

    @Test
    fun aPaperOfOneRoadIsMissedOnTheOther() {
        val other = "For example: e1 line 12 > Say: \"Did you ask the others too?\""
        assertEquals(listOf("x:1 $BEFORE file(note), $COMES e3 line 17. $other"), asked(LAST_DAY, setOf("note")))
    }

    private fun asked(
        episode: Int,
        vararg needs: Set<String>,
    ): List<String> {
        val season = title.season()
        val input = SeasonInput(title.source, season.tree, season.episodes)
        val pack = season.episodes.first { it.pack.header.episode == episode }.pack
        val question = pack.ops.indexOfLast { it is Op.Ask }
        val me =
            title.source.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val papers = needs.map { files -> files.map { Target.File(AssetId(it)) }.toSet() }
        return PaperRoads(
            input,
            me,
        ).problems(SourceRef("x", FIRST_DAY), Fact.Passed(episode, question), papers).map(Problem::shown)
    }

    private fun file(
        id: String,
        gate: String,
    ) = "[[file]]\nid = \"$id\"\nfolder = \"desk\"\nname = \"$id\"\nkind = \"document\"\n" +
        "date = \"03 Mar 2031\"\ndoc = \"$id\"\nvisibleFrom = \"$gate\"\n"

    private companion object {
        const val FIRST_DAY = 1
        const val LAST_DAY = 3
        const val PORTER = "+ P09 | What the porter said | Key 3 went to somebody who smelled of oil."
        const val BEFORE = "This is asked before he has"
        const val COMES = "and nothing else helps him. It comes at"
    }
}
