package studio.script.compiler.check

import org.junit.Test
import studio.script.compiler.bind.story.ExamTitle
import studio.script.compiler.bind.story.ExamTitle.Refusal
import kotlin.test.assertEquals

/** A lock whose clue was said before the story began. */
class OldChatClueTest {
    private val bag = "10:01 Nell: The bag is yours for a quarter of an hour.\n"
    private val title = ExamTitle().script(bag, "$TOLD$bag").bind(CLUE, OLD_CLUE)

    private fun refused(
        title: ExamTitle,
        line: Int,
    ) {
        val text = "clue 1 is not read on every road before the question at e1.story line $line"
        assertEquals(Refusal("[[lock]]", "[[lock]] $text"), title.refusal())
    }

    /** He reads the old chat in the file that holds it. So the clue is his once such a file is open, and no earlier. */
    @Test
    fun `it is read where a file with the old chat is open`() {
        val late = "{ episode = 1, anchor = 'message(mine-nell, 11.00, \"Thank you\")' }"
        val early = "{ episode = 1, anchor = 'message(mine-nell, 10.01, \"The bag\")' }"
        val phrase = "'phrase(message(mine-old, \"The day\"), \"fourteenth\")'"
        for (clue in listOf(OLD_CLUE, phrase, "'thread(mine-old)'")) {
            val asked = title.bind(OLD_CLUE, clue)
            ExamTitle.assertGood(asked.year(ALWAYS))
            ExamTitle.assertGood(asked.year(early))
            ExamTitle.assertGood(asked.year(late).year(ALWAYS, "copy"))
            refused(asked, LINE)
            refused(asked.year(late), LINE)
            refused(asked.year(late).year(late, "copy"), LINE)
        }
        val asked = "? Is it hers?\n- [ok] Yes => So be it. {HERS}\n- [ok] No => So be it.\n"
        val fork = title.script(bag, "$asked% IF HERS | She said so\n$bag% END\n")
        refused(fork.year(early), LINE + FORK)
        ExamTitle.assertGood(fork.year(early).year(ALWAYS, "copy"))
    }

    /** The lock closes the folder of the old chat too. What opens it does not lie in it, but may lie in another folder. */
    @Test
    fun `it lies behind the lock of its folder`() {
        val shut = title.bind("before = { phone = \"found\" }", "before = { folder = \"garage\" }").year(ALWAYS)
        refused(shut, LINE)
        ExamTitle.assertGood(shut.year(ALWAYS, "copy", "hall"))
    }

    /** One more file with the old chat in it. */
    private fun ExamTitle.year(
        opens: String,
        id: String = "year",
        folder: String = "garage",
    ): ExamTitle {
        val shelf = if (folder == "garage") "" else "[[folder]]\nid = \"$folder\"\nname = \"$folder\"\n"
        val file =
            "[[file]]\nid = \"$id\"\nfolder = \"$folder\"\nname = \"$id\"\nkind = \"old-chat\"\n" +
                "date = \"1 May 2031\"\nthread = \"mine-old\"\nvisibleFrom = $opens\n"
        return copy(files = files.mapValues { (name, text) -> if (name == "files.toml") text + shelf + file else text })
    }

    private companion object {
        /** The line of the question, and how many lines the fork puts before it. */
        const val LINE = 12
        const val FORK = 5
        const val ALWAYS = "\"always\""
        const val CLUE = "'message(mine-nell, 10.00, \"She moved\")'"
        const val OLD_CLUE = "'message(mine-old, \"The day\")'"
        const val TOLD = "@ ARCHIVE · Old\n01 Apr 2030 Nell: The day is the fourteenth of July.\n@ Nell\n"
    }
}
