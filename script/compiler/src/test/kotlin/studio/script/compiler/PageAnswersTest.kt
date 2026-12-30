package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.model.ir.ClauseTarget
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What becomes of a page that says more than he was asked for, or two things that cannot both be true. */
internal class PageAnswersTest {
    @get:Rule val temp = TemporaryFolder()

    /** Two words are what he was asked for. Whoever sends a third has said more, and hears another answer to it. */
    @Test
    fun aThirdWordReachesAnotherAnswer() {
        val words =
            FormRoom.of(
                temp.newFolder().toPath(),
                FormRoom.REPLY,
                FormRoom.answers("clauses(least(3))", "clauses(most(2))"),
            )
        assertEquals("", words.faults())
        val answered = { page: List<String> ->
            words.writing.options
                .first { option -> option.targets.any { (it as ClauseTarget).allows(page) } }
                .label
        }
        for (page in listOf(
            listOf("me"),
            listOf("not", "me"),
            listOf("nell", "not"),
        )) {
            assertEquals("You sign", answered(page))
        }
        assertEquals("A letter", answered(listOf("not", "me", "nell")))
        val gap =
            FormRoom.of(
                temp.newFolder().toPath(),
                FormRoom.REPLY,
                FormRoom.answers("clauses(least(4))", "clauses(most(2))"),
            )
        assertContains(gap.faults(), "clauses(least(4)): no page has all of this")
        val open =
            FormRoom.of(
                temp.newFolder().toPath(),
                FormRoom.REPLY,
                FormRoom.answers("clauses(most(1))", "clauses(most(2))"),
            )
        assertContains(open.faults(), "nobody answers him:\n    Not me Nell\n1 of the 7 pages")
    }

    /** What the form itself refuses needs no answer, and what it lets through alone does. */
    @Test
    fun aPairThatMayNotStandTogetherIsNoPage() {
        val rule = "rules = [{ apart = [\"early\", \"knew\"], why = \"Did you know, or not?\" }]"
        val form = FormRoom.FORM.replace(Regex("rules = .*"), rule)

        fun room(signed: String) =
            FormRoom.of(temp.newFolder().toPath(), form, FormRoom.answers("clauses(knew, tuesday)", signed))
        assertEquals("", room("clauses(most(1))").faults())
        assertContains(
            room("clauses(monday, knew)").faults(),
            "the form itself refuses every such page with \"Did you know, or not?\"",
        )
        assertContains(
            room("clauses(needs(early))").faults(),
            "nobody answers him:\n    On Tuesday I had the key.\n2 of the 4 pages",
        )
    }
}
