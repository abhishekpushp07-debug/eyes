package studio.script.compiler.check

import org.junit.Test
import studio.script.compiler.bind.story.DAY_BEFORE
import studio.script.compiler.bind.story.ExamTitle
import studio.script.compiler.bind.story.ExamTitle.Refusal
import studio.script.compiler.bind.story.errors
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** He may leave a folder shut. Which questions he can still get past then, and which he cannot. */
class ShutLockTest {
    private val stuck = ExamTitle(script = LEFT_SHUT, bind = lock("garage", "What opens the garage") + ASKED + PAPERS)

    private fun assertStuck(
        title: ExamTitle,
        road: String = "",
    ) {
        val text = "garage can have stayed shut here$road, and without it nobody gets on"
        assertEquals(Refusal(QUESTION, "[[lock]] $text: ask this only where it was opened"), title.refusal())
    }

    @Test
    fun `a question that he can leave holds nobody`() {
        assertStuck(stuck)
        ExamTitle.assertGood(stuck.bind(RETRY, "resolve = \"optional\""))
    }

    @Test
    fun `a question whose time runs out holds nobody`() {
        val once = stuck.bind(RETRY, "resolve = \"commit\"")
        assertStuck(once)
        val van = "targets = ['line(cars, 1)']\n"
        ExamTitle.assertGood(once.bind("\"commit\"", "\"commit\"\ndeadline = 60").bind(van, "${van}onTimeout = true\n"))
    }

    @Test
    fun `a right answer that lies open leads on`() = ExamTitle.assertGood(stuck.bind(CAR, OPEN))

    @Test
    fun `one open way to the right answer is enough`() = ExamTitle.assertGood(stuck.bind(CAR, "$CAR, $OPEN"))

    @Test
    fun `a lock that is not the first of the evening holds him just as well`() = assertStuck(two(CAR))

    /** One way lies behind each lock, and he has left both shut. Red on c5e351e6d: each lock is looked at alone. */
    @Test
    fun `two ways behind two locks are no way for whoever left both shut`() {
        ExamTitle.assertGood(two("$CAR, $OPEN"))
        val said = two("$CAR, $LIST").compile().errors.map { it.message }
        assertTrue(said.any { "stayed shut" in it }, "He stands there for good and nobody was told: $said")
    }

    /** On each road he has to open one of the two, so one of the two ways is always open. Nobody has to open both. */
    @Test
    fun `whoever has opened one of the two gets on`() {
        val hers = "? Is it hers?\n- [ok] Yes => So be it. {HERS}\n- [ok] No => So be it.\n% IF HERS | It is hers\n"
        val apart =
            two("$CAR, $LIST")
                .script("? UNLOCK · What opens the attic?", "$hers? UNLOCK · What opens the attic?")
                .script(
                    "? UNLOCK · What opens the garage?",
                    "% END\n% IF -HERS | It is not\n? UNLOCK · What opens the garage?",
                ).script(QUESTION, "% END\n$QUESTION")
        val stuck = apart.compile().errors.map { it.message }
        assertEquals(
            listOf("attic, garage can have stayed shut here (IF HERS or IF -HERS), and without them nobody gets on"),
            stuck.map(::said),
        )
        ExamTitle.assertGood(
            apart.bind("deadline = 60\n", "$RETRY\n").bind("at = \"Never\"\nonTimeout = true\n", "at = \"Never\"\n"),
        )
    }

    /** What stands on a card is answered with one press, whatever he has left shut. */
    @Test
    fun `an answer without a place lies behind no lock`() =
        ExamTitle.assertGood(stuck.bind("targets = [$CAR]\n", "").bind("targets = ['line(cars, 1)']\n", ""))

    private fun said(message: String) = message.substringAfter("[[lock]] ").substringBefore(": ask")

    @Test
    fun `a lock of a later evening is judged where it stands`() {
        val today = "{ episode = 2, anchor = 'message(mine-nell, 10.00, \"The plate\")' }"
        val files = stuck.files.mapValues { it.value.replace("\"always\"", today) }
        val before = listOf(DAY_BEFORE to "")
        assertStuck(stuck.copy(script = LEFT_SHUT.replace("EP 1", "EP 2"), files = files, before = before))
    }

    /** Whoever is asked for the code has to open it here. The others were never asked. */
    @Test
    fun `the writer hears on which road it stayed shut`() {
        val hers = "? Is it hers?\n- [ok] Yes => So be it. {HERS}\n- [ok] No => So be it.\n% IF HERS | It is hers\n"
        val title =
            stuck
                .script("? UNLOCK", "$hers? UNLOCK")
                .script(QUESTION, "% END\n$QUESTION")
                .bind("deadline = 60\n", "$RETRY\n")
                .bind("at = \"Never\"\nonTimeout = true\n", "at = \"Never\"\n")
        assertStuck(title, " (IF -HERS)")
    }

    /** The attic comes first, and what he is asked lies in the garage. */
    private fun two(ways: String): ExamTitle {
        val asked = "? UNLOCK · What opens the attic?\n- [ok] The plate => It opens. {ATTIC}\n- [x] Never mind => No.\n"
        val files = ExamTitle().files.mapValues { (name, text) -> if (name == "files.toml") text + ATTIC else text }
        return ExamTitle(
            script = LEFT_SHUT.replace("? UNLOCK", "$asked? UNLOCK"),
            bind =
                lock("attic", "What opens the attic") + lock("garage", "What opens the garage") +
                    ASKED.replace(CAR, ways) + PAPERS + PAPER.replace("cars", "list"),
            files = files,
        )
    }

    private companion object {
        const val QUESTION = "? What stands in front of the gate?"
        const val RETRY = "resolve = \"retry\""
        const val CAR = "'file(cars)'"
        const val LIST = "'file(list)'"
        const val OPEN = "'message(mine-nell, 10.00, \"The plate\")'"
        const val LEFT_SHUT = """
= EP 1 | The List | 9 May 2031 | A folder with a lock.
@ Nell
10:00 Nell: The plate of the car opens it. [photo]
? UNLOCK · What opens the garage?
- [ok] The plate => It opens. {OPEN}
- [x] Never mind => Not now.
$QUESTION
- [ok] The car => Nobody has moved it.
- [x] The van => Look again.
! 11:05 · Chats · One new message.
"""
        const val ASKED =
            "[[choice]]\nat = \"What stands\"\n$RETRY\n[[choice.option]]\nat = \"The car\"\n" +
                "targets = [$CAR]\n[[choice.option]]\nat = \"The van\"\ntargets = ['line(cars, 1)']\n"
        const val PAPER = "[[doc]]\nid = \"cars\"\ntemplate = \"typed\"\npages = [\"One line\"]\n"
        const val PAPERS =
            "[[art]]\nat = 'message(mine-nell, 10.00, \"The plate\")'\nassets = [\"gate\"]\n" +
                "[[art.regions]]\nid = \"plate\"\nshape = \"rect\"\ncoords = [0.1, 0.1, 0.2, 0.2]\n" +
                "altLabel = \"A plate\"\n$PAPER"
        const val ATTIC =
            "[[folder]]\nid = \"attic\"\nname = \"Attic\"\n[[file]]\nid = \"list\"\nfolder = \"attic\"\n" +
                "name = \"List\"\nkind = \"document\"\ndate = \"1 May 2031\"\ndoc = \"list\"\nvisibleFrom = \"always\"\n"

        fun lock(
            folder: String,
            asked: String,
        ) = "[[lock]]\nid = \"$folder\"\npad = { kind = \"digits\", length = 4, marks = [1, 2, 3] }\nminutes = 4\n" +
            "before = { folder = \"$folder\" }\nat = \"UNLOCK · $asked\"\nclues = ['hotspot(gate, plate)']\n" +
            "[[choice]]\nat = \"UNLOCK · $asked\"\ndeadline = 60\n[[choice.option]]\nat = \"The plate\"\n" +
            "targets = ['text(\"1232\")']\n[[choice.option]]\nat = \"Never\"\nonTimeout = true\n"
    }
}
