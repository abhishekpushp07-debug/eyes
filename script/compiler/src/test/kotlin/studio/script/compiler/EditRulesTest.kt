package studio.script.compiler

import studio.script.model.story.EditTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** From what the writer types to what he reads. */
@Suppress("MagicNumber")
internal class EditRulesTest {
    private fun edit(
        at: String,
        of: String,
    ) = "[[edit]]\nat = '$at'\nof = '$of'\n"

    private fun faults(rows: String): List<String> = FeedTitle(Evening(EVENING, rows)).faults

    private fun fault(
        at: String,
        of: String,
    ): String = faults(edit(at, of)).single()

    @Test
    fun theExampleOfThePageIsRight() {
        val title = FeedTitle(Evening(EVENING, FeedTitle.example("edits")))
        assertEquals(emptyList(), title.faults)
        val edits =
            assertNotNull(
                EditTable.TABLE.of(
                    title.season.episodes
                        .single()
                        .pack,
                ),
            ).edit
        assertEquals(
            listOf(8 to 3, 9 to 3),
            edits.map { edit -> edit.at.pc to edit.of.pc }.map { (at, of) ->
                title.lineOf(at) to
                    title.lineOf(of)
            },
        )
    }

    @Test
    fun anybodyMayTakeAMessageDownAndAPictureToo() {
        assertEquals(emptyList(), faults(edit(DELETED, "message(bruno, \"Hello\")")))
        assertEquals(emptyList(), faults(edit(DELETED, "message(bruno, \"[photo]\")")))
    }

    @Test
    fun theLineTellsOfAChangeAndBringsTheWords() {
        val hello = "message(bruno, \"Hello\")"
        assertEquals(
            "e1.bind.toml:2 Line 16 does not change a message, as event(\"This message was deleted\") does",
            fault("event(\"The lamp\")", hello),
        )
        assertContains(fault("event(\"Bruno · online\")", hello), "Line 17 does not change a message")
        assertEquals(
            "e1.bind.toml:2 Line 15 brings no new words. The pattern for msg.edited in title.toml must catch them as (?<text>…)",
            fault("event(\"22:09 · Bruno changed\")", hello),
        )
        assertEquals(
            listOf("e1.bind.toml:5 Line 13 changes a message already"),
            faults(edit(DELETED, hello) + edit(DELETED, "message(bruno, \"[photo]\")")),
        )
    }

    @Test
    fun theMessageStandsFurtherUpInTheSameChat() {
        assertEquals("e1.bind.toml:3 Line 8 is not a message, so nothing in it can change", fault(CHANGE, CHANGE))
        assertEquals(
            "e1.bind.toml:3 Line 5 stands under another @ heading than line 8",
            fault(CHANGE, "message(bruno, \"Hello\")"),
        )
        assertEquals(
            "e1.bind.toml:3 Line 10 is only written after line 8",
            fault(CHANGE, "message(page, \"On the night bus\")"),
        )
    }

    @Test
    fun onlyTheWriterBringsNewWordsAndOnlyForWords() {
        assertEquals(
            "e1.bind.toml:3 Line 7 is not from Ines Holm, so Ines Holm cannot change its words",
            fault(CHANGE, "message(page, \"Nice coat\")"),
        )
        assertEquals(
            "e1.bind.toml:3 Line 12 is not plain text, so no words can change. Delete it instead",
            fault("event(\"22:08 · Bruno changed\")", "message(bruno, \"[photo]\")"),
        )
    }

    private fun FeedTitle.lineOf(pc: Int): Int =
        season.episodes
            .single()
            .sources.refs[pc]
            .line

    private companion object {
        const val CHANGE = "event(\"21:58 · Ines changed\")"
        const val DELETED = "event(\"This message was deleted\")"
        const val EVENING = """
            @ Noticeboard · Ines
            21:40 Ines: Last train and nobody on the platform.
            @ Bruno
            21:41 Bruno: Hello?
            @ Noticeboard · Ines
            21:55 Bruno: Nice coat, by the way.
            * 21:58 · Ines changed it to "Last train. Almost nobody on the platform."
            * 22:01 · Ines changed it to "Not one."
            22:05 Ines: On the night bus.
            @ Bruno
            22:07 Bruno: [photo]
            * This message was deleted
            * 22:08 · Bruno changed it to "Look at this."
            * 22:09 · Bruno changed it to ""
            * The lamp flickers.
            * Bruno · online
        """
    }
}
