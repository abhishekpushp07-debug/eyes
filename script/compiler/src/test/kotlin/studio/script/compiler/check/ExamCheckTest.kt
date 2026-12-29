package studio.script.compiler.check

import org.junit.Test
import studio.kernel.ProblemCode
import studio.script.compiler.bind.story.ExamTitle
import studio.script.compiler.bind.story.ExamTitle.Refusal
import studio.script.compiler.bind.story.errors
import kotlin.test.assertEquals

class ExamCheckTest {
    private val good = ExamTitle()

    private fun assertRefused(
        title: ExamTitle,
        line: String,
        text: String,
    ) = assertEquals(Refusal(line, text), title.refusal())

    /**
     * An option for the end without a deadline comes only when an empty purse ends a visit. Everywhere else the writer
     * reads what he always read, also in a title that has never heard of phones.
     */
    @Test
    fun `an option for the end needs a deadline or an examination with minutes`() {
        val asked = good.script("! 11:05", "$SLEEP! 11:05").bind("[[doc]]", "$SLEEPLESS[[doc]]")
        val hello = "= EP 1 | One | 9 May 2031 | Two.\n@ Nell\n10:00 Nell: Hello.\n"
        val plain = ExamTitle("$hello$SLEEP! 11:05 · Chats · Bye.\n", SLEEPLESS, emptyMap())
        for (title in listOf(asked, plain)) {
            assertRefused(title, "[[choice]]", "onTimeout needs one option and a deadline")
            assertEquals(
                ProblemCode.BIND_INVALID,
                title
                    .compile()
                    .errors
                    .single()
                    .code,
            )
            ExamTitle.assertGood(title.bind("at = \"Does\"", "at = \"Does\"\ndeadline = 10"))
        }
    }

    private companion object {
        const val SLEEP = "? Does Nell sleep?\n- [ok] Yes => Good.\n- [x] Say nothing => Good.\n"
        const val SLEEPLESS = "[[choice]]\nat = \"Does\"\n[[choice.option]]\nat = \"Say nothing\"\nonTimeout = true\n"
    }
}
