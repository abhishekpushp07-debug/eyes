package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.book.BookPapersTest.Companion.fact
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A question that nobody can answer looks like any other until somebody plays it. */
internal class TimelineAnswerCheckTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun whatIsOnTheLineCanBeAskedFor() {
        assertEquals(emptyList(), check(SILENCE))
        assertEquals(emptyList(), check(SILENCE.replace(", nell)", ")")))
        assertEquals(emptyList(), check(PAIR, before = CLUE, book = DESK + YARD + road(FAR)))
    }

    @Test
    fun aMessageThatFillsTheSilenceIsNamed() {
        val (told) = check(SILENCE, between = "21:20 Nell: Wait for me.")
        val asked = "\"Nineteen minutes\" asks for the silence from 21:10 to 21:29 on the line of Nell"
        assertEquals("$asked, and nobody can find that: a message of 21:20 (e1 line 5) fills it.", told)
        // In another chat, or in what he hears to an answer, she is as much alive.
        for (other in listOf("@ GROUP · Night Desk\n21:20 Nell: All of you.\n@ Nell", HEARD)) {
            assertContains(check(SILENCE, between = other).single(), "fills it", message = other)
        }
        assertEquals(emptyList(), check(SILENCE, between = "@ GROUP · Night Desk\n21:20 Kit: All of you.\n@ Nell"))
        assertEquals(emptyList(), check(SILENCE, after = "21:41 Nell: It was 21.20 when I left."))
    }

    @Test
    fun aSilenceWithoutItsEndIsNone() {
        val late = SILENCE.replace("21:29", "21:28")
        assertContains(check(late).single(), "nothing on the line of Nell begins at 21:28.")
        assertContains(check(SILENCE, book = "shortest = 20\n$DESK").single(), "nothing shorter than 20 minutes")
        val vague = SILENCE.replace("21:29", "21:20")
        val clue = YARD.replace("21:27", "21:20")
        assertEquals(emptyList(), check(vague, before = CLUE, book = DESK + clue + "about = 5\n"))
        assertContains(check(vague, before = CLUE, book = DESK + clue + "about = 6\n").single(), "only about right")
    }

    /** The gate printed 21:10 and is seven minutes fast. */
    @Test
    fun aClockLearnedAfterTheQuestionIsNotTurned() {
        val asked = SILENCE.replace("21:10", "20:50").replace("21:29", "21:03")
        val book = CLOCK + DESK + YARD.replace("21:27", "21:10") + GATE
        assertEquals(emptyList(), check(asked, first = "20:50 Nell: $FAST", before = CLUE, book = book))
        val late = book.replace("20:50", "21:41")
        val (told) = check(asked, first = "20:50 Nell: Hello.", before = CLUE, after = "21:41 Nell: $FAST", book = late)
        assertContains(told, "pin(P01) of 21:03 stands there only by the right clock")
        assertContains(told, "what tells of the clock \"Gate register\" comes after this question (e1 line 12).")
        // Only by the right clock is she in the yard while the desk still has her.
        val pair = "set(pin(P01), message(nell, 21:10, \"I am\"))"
        val desk = fact("message(nell, 21:10, \"I am leaving\")", "place = \"West Library\"")
        val both = late.replace(DESK, desk).replace("21:10\"", "21:17\"") + road(NEAR)
        val (only) = check(pair, first = "20:50 Nell: Hello.", before = CLUE, after = "21:41 Nell: $FAST", book = both)
        assertContains(only, "they disagree only by the right clock, and what tells of the clock \"Gate register\"")
    }

    @Test
    fun aPairThatDoesNotDisagreeSaysWhereTheTwoWere() {
        val (told) = check(PAIR, before = CLUE, book = DESK + YARD)
        assertContains(told, "asks for pin(P01) against message(nell, \"Good night.\"), and nobody can find that")
        assertContains(told, "they do not disagree: Nell is at Yard at 21:27 and Nell is at West Library at 21:29.")
        val nowhere = check(PAIR, before = CLUE, book = DESK.replace("place = \"West Library\"", "") + YARD + road(FAR))
        assertContains(nowhere.single(), "Nell is somewhere, for the book names no place, at 21:29")
        val near = check(PAIR, before = CLUE, book = DESK + YARD + road(NEAR))
        assertContains(near.single(), "they do not disagree")
        val silent = check(PAIR, before = CLUE, book = DESK)
        assertContains(silent.single(), "pin(P01) says nothing about a time")
    }

    @Test
    fun aThingThatIsGrantedLaterIsNotThereYet() {
        val (pair) = check(PAIR, after = CLUE, book = DESK + YARD + road(FAR))
        assertContains(pair, "nobody can find that: pin(P01) comes after this question (e1 line 10).")
        val ends = SILENCE.replace("21:29", "21:27")
        assertEquals(emptyList(), check(ends, before = CLUE, book = DESK + YARD))
        assertContains(
            check(ends, after = CLUE, book = DESK + YARD).single(),
            "pin(P01) of 21:27 comes after this question",
        )
        val book = DESK + YARD + road(FAR)
        assertEquals(emptyList(), check(PAIR, before = CLUE, book = book, pins = MANUAL))
        val passed = "$CLUE\n@ GROUP · Night Desk\n21:31 Kit: So?\n@ Nell"
        assertContains(
            check(PAIR, before = passed, book = book, pins = MANUAL).single(),
            "the offer can pass (e1 line 6)",
        )
    }

    /** The phone gives the number a line of its own, so the silence of the one behind it never ends there. */
    @Test
    fun aNumberWithoutANameEndsNobodysSilence() {
        val number = "@ +44 001\n21:25 Nell: It is me.\n@ Nell"
        val asked = SILENCE.replace("21:29", "21:25")
        val (told) = check(asked, between = number)
        assertContains(
            told,
            "a message of 21:25 (e1 line 6) comes from a number without a name, so it stands on a line of its own.",
        )
        // Nor does it fill one, and two of its messages have a silence between them that belongs to nobody.
        assertEquals(emptyList(), check(SILENCE, between = number))
        val twice = number.replace("@ +44 001", "@ +44 001\n21:12 Nell: Who is there?")
        assertEquals(emptyList(), check("span(\"$DAY, 21:12\", \"$DAY, 21:25\")", between = twice))
        assertEquals(ONE, check("span(\"$DAY, 21:12\", \"$DAY, 21:25\", nell)", between = twice).size)
    }

    @Test
    fun everyRoadIsLookedAt() {
        val fork = "? Where first?\n- [ok] The mill => Fine. {MILL}\n- [ok] The hut => Fine. {HUT}\n"
        val some = "$fork% IF MILL | the lane\n21:20 Nell: Wait for me.\n% END"
        val (told) = check(SILENCE, between = some)
        assertContains(told, "not everybody can find that: a message of 21:20 (e1 line 9) fills it.")
        assertContains(told, "For example: e1 line 5 > The mill")
        val clue = "$fork% IF HUT | the path\n$CLUE\n% END"
        val (gone) = check(PAIR, before = clue, book = DESK + YARD + road(FAR))
        assertContains(gone, "pin(P01) comes only on the road HUT (e1 line 10)")
        assertContains(gone, "For example: e1 line 6 > The mill")
        // Whoever is asked there has it.
        val inside = "$fork% IF HUT | the path\n$CLUE"
        assertEquals(emptyList(), check(PAIR, before = inside, after = "% END", book = DESK + YARD + road(FAR)))
    }

    /** She only says it to somebody who was wrong first, and the question comes to him all the same. */
    @Test
    fun whatAWrongAnswerBringsMayBeThere() {
        val miss = "? Ask her\n- [x] Wait? => Nell: \"No.\"\n- [ok] Good night. => You look at the lamps."
        val question = "[[choice]]\nat = \"Ask her\"\nresolve = \"retry\"\n"
        val between = "@ GROUP · Night Desk\n21:20 Kit: So?\n@ Nell\n$miss"
        assertContains(check(SILENCE, between = between, pins = question).single(), "fills it")
        assertEquals(
            emptyList(),
            check(SILENCE, between = between.replace("Nell: \"No.\"", "She shrugs."), pins = question),
        )
    }

    @Test
    fun aWrongAnswerHasToBePossibleOnce() {
        val book = CLOCK + DESK + YARD.replace("21:27", "21:20") + GATE
        val known = "20:50 Nell: $FAST"
        val right = SILENCE.replace("21:10", "21:13")
        val unturned = SILENCE.replace("21:10", "21:20")
        assertEquals(emptyList(), check(right, wrong = unturned, first = known, before = CLUE, book = book))
        val (told) = check(right, wrong = SILENCE, first = known, before = CLUE, book = book)
        assertContains(told, "\"Ten minutes\" asks for the silence from 21:10 to 21:29")
        assertContains(told, "pin(P01) of 21:13 fills it")
        val pair = "set(pin(P01), pin(P02))"
        val old = "+ P02 | Old ticket | Nobody can read it."
        val (never) = check(right, wrong = pair, first = known, before = CLUE, after = old, book = book)
        assertContains(never, "pin(P02) says nothing about a time")
        assertEquals(emptyList(), check(right, wrong = PAIR, first = known, before = CLUE, book = book))
    }

    @Test
    fun withoutAFactThereIsNoTimeline() {
        assertContains(check(SILENCE, book = "").single(), "Episode 1 has no timeline")
        assertContains(check(SILENCE, book = null).single(), "Episode 1 has no timeline")
    }

    /** What stood in the chat before the story began lies on the line like everything else. */
    @Test
    fun anOldChatHasSilencesToo() {
        fun seeds(vararg times: String) =
            times.joinToString(prefix = "[[seed]]\nthread = \"nell\"\nmessages = [", postfix = "]\n") {
                "{ date = \"27 Feb 2028\", time = \"$it\", sender = \"nell\", text = \"At $it.\" }"
            }
        val asked = SILENCE.replace(DAY, "27 Feb 2028")
        assertEquals(emptyList(), check(asked, history = seeds("21:10", "21:29")))
        val (told) = check(asked, history = seeds("21:10", "21:20", "21:29"))
        assertContains(told, "a message of 21:20 fills it")
    }

    /** The mistake is an error at the block of the question, told once, and a broken book is not told twice. */
    @Test
    fun theCompilerSaysItAtTheQuestion() {
        val folder = temp.newFolder().toPath()
        compile(folder, "21:20 Nell: Wait for me.", DESK)
        val problem = problems(folder).single { it.code == ProblemCode.BIND_TIMELINE_NO_ANSWER }
        assertEquals(Severity.ERROR, problem.severity)
        val bind = "e1.bind.toml"
        assertEquals(bind to ONE, problem.ref?.let { it.file to it.line })
        Files.writeString(folder.resolve(TimelineBook.FILE), "[[fact]]\nwhere = 3")
        assertEquals(emptyList(), problems(folder).filter { it.code == ProblemCode.BIND_TIMELINE_NO_ANSWER })
    }

    private fun problems(folder: Path) =
        assertNotNull(ManifestReader.read(folder).getOrNull())
            .let { checkSeason(it, it.manifest.seasons.single()).problems }

    private fun compile(
        folder: Path,
        between: String,
        book: String,
    ) {
        SmallTitle(folder, listOf(script("", between, "", "")), listOf(question(SILENCE, null)))
        Files.createDirectories(folder.resolve("book"))
        Files.writeString(folder.resolve(TimelineBook.FILE), book)
    }

    /** What the check says of one evening. [first], [between], [before] and [after] stand at their places in the script. */
    @Suppress("LongParameterList")
    private fun check(
        right: String,
        wrong: String? = null,
        first: String = "",
        between: String = "",
        before: String = "",
        after: String = "",
        book: String? = DESK,
        pins: String = "",
        history: String? = null,
    ): List<String> {
        val scripts = listOf(script(first, between, before, after))
        val binding = question(right, wrong) + pins
        val title = SmallTitle(temp.newFolder().toPath(), scripts, listOf(binding), history = history)
        val errors = title.season.problems.filter { it.severity == Severity.ERROR }
        assertEquals(emptyList(), errors.filter { it.code != ProblemCode.BIND_TIMELINE_NO_ANSWER })
        return TimelineAnswerCheck(title.input(), book?.let(title::book)).check().map { it.message }
    }

    private companion object {
        const val ONE = 1
        const val NEAR = 2
        const val FAR = 12
        const val DAY = "28 Feb 2028"
        const val SILENCE = "span(\"$DAY, 21:10\", \"$DAY, 21:29\", nell)"
        const val PAIR = "set(pin(P01), message(nell, 21:29, \"Good\"))"
        const val CLUE = "+ P01 | Tram ticket | Stamped at 21.27."
        const val MANUAL = "[[pin]]\nid = \"P01\"\ngrant = \"manual\"\nsource = 'message(nell, 21:29, \"Good\")'\n"
        const val HEARD =
            "@ GROUP · Night Desk\n21:20 Kit: So?\n@ Nell\n" +
                "? Reply\n- [ok] Where are you? => Nell: \"Here.\"\n- [ok] Say nothing. => You look at the lamps."
        const val FAST = "The gate clock runs fast."
        const val GATE = "clock = \"gate\"\n"
        val DESK = fact("message(nell, 21:29, \"Good night\")", "place = \"West Library\"")
        val YARD = fact("pin(P01)", "who = \"nell\"\nplace = \"Yard\"\nat = \"$DAY · 21:27\"")
        const val CLOCK =
            "[[clock]]\nid = \"gate\"\nname = \"Gate register\"\nfast = 7\n" +
                "learned = 'message(nell, 20:50, \"The gate clock\")'\n"

        fun road(minutes: Int) = "[[road]]\nfrom = \"West Library\"\nto = \"Yard\"\nminutes = $minutes\n"

        fun question(
            right: String,
            wrong: String?,
        ) = "[[choice]]\nat = \"When did nobody\"\npresent = \"tool\"\ntool = \"timeline\"\n" +
            "[[choice.option]]\nat = \"Nineteen minutes\"\ntargets = ['$right']\n" +
            "[[choice.option]]\nat = \"Ten minutes\"\n" + (if (wrong == null) "" else "targets = ['$wrong']\n")

        fun script(
            first: String,
            between: String,
            before: String,
            after: String,
        ) = listOf(
            "= EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.",
            "* 20:00 · You are at West Library · the lamps go out",
            "@ Nell",
            first,
            "21:10 Nell: I am leaving the desk now.",
            between,
            "21:29 Nell: Good night.",
            before,
            "? When did nobody see her?\n- [ok] Nineteen minutes => Good.\n- [x] Ten minutes => No.",
            "21:40 Nell: Are you still there?",
            after,
            "* 22:00 · You are at Yard · the gate is shut",
            "! 23:20 · Catalogue · Nothing is due.",
        ).filter { it.isNotEmpty() }.joinToString("\n")
    }
}
