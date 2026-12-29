package studio.script.compiler

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.bind.EditBinding
import studio.script.compiler.bind.EditRow
import studio.script.compiler.bind.editKeys
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class EditBindingTest {
    private val lines = FeedFixture(EVENING).first

    private fun edits(toml: String): Outcome<List<EditRow>> =
        EditBinding(lines).read(FeedFixture.blocks(toml, editKeys))

    private fun line(text: String): Int = lines.pack.ops.indexOfFirst { it !is Op.Enter && text in it.toString() }

    private fun edit(
        at: String,
        of: String,
    ) = "[[edit]]\nat = '$at'\nof = '$of'\n"

    /** The one refusal of [toml], which must speak about the block on [line] of the binding file. */
    private fun refused(
        toml: String,
        line: Int = 1,
    ): String {
        val problem = edits(toml).problemsOrEmpty().single()
        assertEquals("e1.bind.toml" to line, assertNotNull(problem.ref).let { it.file to it.line })
        return problem.message
    }

    @Test
    fun theExampleOfTheGuideChangesOneMessageTwice() {
        val example =
            Fixtures
                .read("docs/bindings.md")
                .substringAfter("## Changed words")
                .substringAfter("```toml\n")
                .substringBefore("```")
        val platform = line("Last train and nobody")
        val expected = listOf(EditRow(line("Almost"), platform), EditRow(line("Not one"), platform))
        assertEquals(expected, edits(example).getOrNull(), edits(example).problemsOrEmpty().toString())
        assertEquals(emptyList(), edits("").getOrNull())
    }

    @Test
    fun aDeletionNeedsNoNewWords() {
        val deleted = edit(DELETED, "message(bruno, \"Did you\")")
        assertEquals(listOf(EditRow(line("msg.deleted"), line("Did you"))), edits(deleted).getOrNull())
        val photo = edit(DELETED, "message(bruno, \"[photo]\")")
        assertEquals(listOf(EditRow(line("msg.deleted"), line("photo"))), edits(photo).getOrNull())
        assertContains(refused(deleted + deleted, FOURTH), "already changes a message in the block on line 1")
    }

    @Test
    fun onlyTheWriterChangesTheWordsOfAnEarlierMessageInTheSameChat() {
        assertContains(
            refused(edit(CHANGE, "message(page, \"Nice coat\")")),
            "Bruno wrote line 7. Ines Holm cannot",
        )
        assertContains(refused(edit(CHANGE, "message(bruno, \"Hello\")")), "different @ headings")
        assertContains(refused(edit(CHANGE, "message(page, \"On the night bus\")")), "only written later")
        assertContains(refused(edit(CHANGE, CHANGE)), "Line 8 is not a message")
        val photo = refused(edit("event(\"22:08 · Bruno changed\")", "message(bruno, \"[photo]\")"))
        assertContains(photo, "Line 13 is not plain text")
    }

    @Test
    fun aChangeBringsWords() {
        val hello = "message(bruno, \"Hello\")"
        assertContains(refused(edit("event(\"The lamp\")", hello)), "Line 17 does not edit or delete a message")
        assertContains(refused(edit("event(\"22:09 · Bruno changed\")", hello)), "Line 16 brings no new words")
        val lost = edits(edit("event(\"Nobody said\")", hello)).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_ANCHOR_NOT_FOUND, lost.code)
    }

    private companion object {
        const val FOURTH = 4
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
            22:06 Bruno: Did you see that?
            22:07 Bruno: [photo]
            * This message was deleted
            * 22:08 · Bruno changed it to "Look at this."
            * 22:09 · Bruno changed it to ""
            * The lamp flickers.
        """
    }
}
