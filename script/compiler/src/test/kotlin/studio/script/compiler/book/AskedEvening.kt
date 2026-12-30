package studio.script.compiler.book

import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.book.BookPapersTest.Companion.fact
import kotlin.test.assertEquals

/** One evening of Nell's with a question on the line behind it. Its day is the one that every test here means. */
internal object AskedEvening {
    const val DAY = "28 Feb 2028"
    const val LEAVES = "21:10 Nell: I am leaving the desk now."
    const val KIT = "@ GROUP · Night Desk\n21:20 Kit: So?\n@ Nell"
    const val NIGHT = "21:29 Nell: Good night."
    const val FORK = "? Where first?\n- [ok] The mill => Fine. {MILL}\n- [ok] The hut => Fine. {HUT}"
    const val ASK = "? Reply\n- [ok] Where are you? => Nell: \"Here.\"\n- [ok] Say nothing. => You wait."
    const val MISS = "? Reply\n- [x] Where are you? => Nell: \"Here.\"\n- [ok] Say nothing. => You wait."
    val DESK = fact("message(nell, 21:29, \"Good night\")", "place = \"West Library\"")
    private const val EDITED =
        "\n[[eventPatterns]]\nkind = \"msg.edited\"\npattern = '^(?<who>.+) changed it to \"(?<text>.+)\"$'\n"

    fun span(
        from: String,
        to: String,
        lane: String = ", nell",
    ) = "span(\"$DAY, $from\", \"$DAY, $to\"$lane)"

    /** How the question that begins with Reply goes on after an answer. */
    fun reply(resolve: String) = "[[choice]]\nat = \"Reply\"\nresolve = \"$resolve\"\n"

    /** What the check says of the question behind these [lines]. With an evening [before] it is asked on the second one. */
    @Suppress("LongParameterList")
    fun TemporaryFolder.asked(
        lines: String,
        right: String,
        wrong: String = "",
        binding: String = "",
        after: String = "",
        book: String = DESK,
        before: String? = null,
        files: String? = null,
        history: String? = null,
    ): List<String> {
        val number = listOfNotNull(before, lines).size
        val script =
            listOf(
                "= EP $number | A quiet evening | $DAY | A library closes while nobody counts the returns at all.",
                "* 20:00 · You are at West Library · the lamps go out\n@ Nell",
                lines,
                "? When did nobody see her?\n- [ok] Nineteen minutes => Good.\n- [x] Ten minutes => No.",
                after,
                "@ Nell\n21:50 Nell: Are you still there?\n* 22:00 · You are at Yard · the gate is shut",
                "! 23:20 · Catalogue · Nothing is due.",
            ).filter { it.isNotEmpty() }.joinToString("\n")
        val question =
            "[[choice]]\nat = \"When did nobody\"\npresent = \"tool\"\ntool = \"timeline\"\n" +
                "[[choice.option]]\nat = \"Nineteen minutes\"\ntargets = ['$right']\n" +
                "[[choice.option]]\nat = \"Ten minutes\"\n" + (if (wrong.isEmpty()) "" else "targets = ['$wrong']\n")
        val bindings = listOfNotNull(before?.let { "" }, question + binding)
        val folder = newFolder().toPath()
        val title = SmallTitle(folder, listOfNotNull(before, script), bindings, files, history, EDITED)
        val errors = title.season.problems.filter { it.severity == Severity.ERROR }
        assertEquals(emptyList(), errors.filter { it.code != ProblemCode.BIND_TIMELINE_NO_ANSWER })
        return TimelineAnswerCheck(title.input(), title.book(book)).check().map { it.message }
    }
}
