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

    /** Whoever forgets half of a clock reads which half, and not that somebody stands here for good as well. */
    @Test
    fun `one mistake is told once`() {
        val once = stuck.bind(RETRY, "resolve = \"commit\"")
        val van = "targets = ['line(cars, 1)']\n"
        val there = once.script(QUESTION, "# PHONE: Desk\n@ Kit and Nell\n$QUESTION")
        val visit = there.script("! 11:05", "# PHONE: Ash\n@ Nell\n! 11:05")
        val half =
            mapOf(
                "onTimeout needs one option" to once.bind(van, "${van}onTimeout = true\n"),
                "[[exam]] after 16 minutes" to visit.bind("[[doc]]", "$EXAM[[doc]]"),
            )
        for ((text, title) in half) assertTrue(title.refusal().text.startsWith(text))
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
        assertEquals(
            listOf("attic, garage can have stayed shut here (IF HERS or IF -HERS), and without them nobody gets on"),
            stuckAt(apart),
        )
        ExamTitle.assertGood(
            apart.bind("deadline = 60\n", "$RETRY\n").bind("at = \"Never\"\nonTimeout = true\n", "at = \"Never\"\n"),
        )
    }

    /** A third lock is no harder: all of them can be shut on one road, and one that lies open is enough. */
    @Test
    fun `of three ways behind three locks none is left for whoever opened nothing`() {
        val names = "cellar, attic, garage can have stayed shut here, and without them nobody gets on"
        assertEquals(listOf(names), stuckAt(locked("$CAR, $LIST, $NOTE", "cellar", "attic")))
        ExamTitle.assertGood(locked("$CAR, $LIST, $OPEN", "cellar", "attic"))
    }

    /** He lays two papers together, and each lies behind a lock of its own. One that is shut keeps him there. */
    @Test
    fun `an answer of two things needs both locks open`() {
        val both = locked("'set(file(cars), file(list))'", "attic")
        val names = "attic, garage can have stayed shut here, and without them nobody gets on"
        assertEquals(listOf(names), stuckAt(both))
        // He has to open the garage before the story goes on, so only the attic can have stayed shut.
        val garage = lock("garage", "What opens the garage")
        val opened =
            garage
                .replace(
                    "deadline = 60\n",
                    "$RETRY\n",
                ).replace("at = \"Never\"\nonTimeout = true\n", "at = \"Never\"\n")
        val one = "attic can have stayed shut here, and without it nobody gets on"
        assertEquals(listOf(one), stuckAt(both.bind(garage, opened)))
    }

    /** Two of three will do, so one of them may lie behind a lock that he left shut. */
    @Test
    fun `an answer that needs only some of its things holds nobody who has enough of them`() {
        val open = "message(mine-nell, 10.00, \"The plate\"), pin(P01)"
        val pinned =
            locked(
                "'set(2 of file(cars), $open)'",
            ).script("? UNLOCK", "+ P01 | Old list | Cars of last year.\n? UNLOCK")
        ExamTitle.assertGood(pinned)
        val few = pinned.bind("set(2 of file(cars), $open)", "set(2 of file(cars), file(list), pin(P01))")
        assertEquals(emptyList(), stuckAt(few), "The list lies in no locked folder here")
        val shut = locked("'set(2 of file(cars), file(list), pin(P01))'", "attic")
        val names = "attic, garage can have stayed shut here, and without them nobody gets on"
        assertEquals(
            listOf(names),
            stuckAt(
                shut.script(
                    "? UNLOCK · What opens the attic",
                    "+ P01 | Old list | Cars of last year.\n? UNLOCK · What opens the attic",
                ),
            ),
        )
    }

    /** The conversation of last year is a file in the garage. Its lines lie behind the lock as well. */
    @Test
    fun `a line of an old chat lies behind the lock of its folder`() {
        val title = stuck.shelved(YEAR).script("? UNLOCK", "$TOLD? UNLOCK")
        assertStuck(title.bind(CAR, "'message(mine-old, \"The blue ladder\")'"))
        ExamTitle.assertGood(title.bind(CAR, OPEN))
    }

    /** Old chats of one person lie in two folders. He has the first one open when he is asked, so the second takes nothing. */
    @Test
    fun `a chat that lies in two folders lies open when one of them does`() {
        val title = filedTwice("garage", "attic")
        val must =
            lock(
                "attic",
                "What opens the attic",
            ).replace("deadline = 60\n", "$RETRY\n").replace("onTimeout = true\n", "")
        val open = title.bind(lock("attic", "What opens the attic"), must)
        val moved = open.script.replace(GARAGE, "").replace("! 11:05", "$GARAGE! 11:05")
        ExamTitle.assertGood(open.copy(script = moved))
        val both = moved.replace(ATTIC, "").replace(GARAGE, ATTIC + GARAGE)
        val told = "[[lock]] attic hides the answer and opens only at e1.story line 11, ask this after it"
        assertEquals(
            listOf(told),
            open
                .copy(script = both)
                .compile()
                .errors
                .map { it.message },
        )
    }

    /** On an action he looks for the thing himself, as he does with a tool. */
    @Test
    fun `an action can be stuck behind a lock too`() {
        val act = "at = \"What stands\"\npresent = \"action\""
        val title = stuck.script("? FIND · What", "? What").bind("at = \"FIND · What stands\"", act)
        assertEquals(listOf("garage can have stayed shut here, and without it nobody gets on"), stuckAt(title))
        ExamTitle.assertGood(title.bind("present = \"action\"", "present = \"card\""))
    }

    private fun filedTwice(vararg folders: String): ExamTitle {
        val title = locked("'message(mine-old, \"The blue ladder\")'", "attic")
        val years = folders.joinToString("") { YEAR.replace("year", "year-$it").replace("garage", it) }
        return title.shelved(years).script("? UNLOCK · What opens the attic", "$TOLD? UNLOCK · What opens the attic")
    }

    private fun stuckAt(title: ExamTitle) = title.compile().errors.map { said(it.message) }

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
    private fun two(ways: String): ExamTitle = locked(ways, "attic")

    /** The garage and [others] before it, each with one file behind a lock of its own that can stay shut. */
    private fun locked(
        ways: String,
        vararg others: String,
    ): ExamTitle {
        val held = others.associateWith { mapOf("attic" to "list", "cellar" to "note").getValue(it) }
        val asked =
            others.joinToString("") {
                "? UNLOCK · What opens the $it?\n- [ok] The plate => It opens. {${it.uppercase()}}\n- [x] Never mind => No.\n"
            }
        val shelves = held.entries.joinToString("") { (folder, file) -> shelf(folder, file) }
        val papers = listOf("list", "note").joinToString("") { PAPER.replace("cars", it) }
        val loose = if ("attic" in others) "" else shelf("open", "list")
        return ExamTitle(
            script = LEFT_SHUT.replace("? UNLOCK", "$asked? UNLOCK"),
            bind =
                (others.toList() + "garage").joinToString("") { lock(it, "What opens the $it") } +
                    ASKED.replace(CAR, ways) + PAPERS + papers,
        ).shelved(shelves + loose)
    }

    /** The same with [more] of its folders and files. */
    private fun ExamTitle.shelved(more: String) =
        copy(files = files + ("files.toml" to files.getValue("files.toml") + more))

    private companion object {
        const val QUESTION = "? FIND · What stands in front of the gate?"
        const val EXAM = "[[exam]]\nphone = \"found\"\nminutes = 16\n"
        const val RETRY = "resolve = \"retry\""
        const val CAR = "'file(cars)'"
        const val LIST = "'file(list)'"
        const val NOTE = "'file(note)'"
        const val OPEN = "'message(mine-nell, 10.00, \"The plate\")'"
        const val YEAR =
            "[[file]]\nid = \"year\"\nfolder = \"garage\"\nname = \"Last year\"\nkind = \"old-chat\"\n" +
                "date = \"1 May 2031\"\nthread = \"mine-old\"\nvisibleFrom = \"always\"\n"
        const val TOLD = "@ ARCHIVE · Old\n01 Apr 2030 Nell: The blue ladder stands behind the shed.\n@ Nell\n"
        const val ATTIC =
            "? UNLOCK · What opens the attic?\n- [ok] The plate => It opens. {ATTIC}\n- [x] Never mind => No.\n"
        const val GARAGE =
            "? UNLOCK · What opens the garage?\n- [ok] The plate => It opens. {OPEN}\n- [x] Never mind => Not now.\n"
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
            "[[choice]]\nat = \"FIND · What stands\"\n$RETRY\n[[choice.option]]\nat = \"The car\"\n" +
                "targets = [$CAR]\n[[choice.option]]\nat = \"The van\"\ntargets = ['line(cars, 1)']\n"
        const val PAPER = "[[doc]]\nid = \"cars\"\ntemplate = \"typed\"\npages = [\"One line\"]\n"
        const val PAPERS =
            "[[art]]\nat = 'message(mine-nell, 10.00, \"The plate\")'\nassets = [\"gate\"]\n" +
                "[[art.regions]]\nid = \"plate\"\nshape = \"rect\"\ncoords = [0.1, 0.1, 0.2, 0.2]\n" +
                "altLabel = \"A plate\"\n$PAPER"

        fun shelf(
            folder: String,
            file: String,
        ) = "[[folder]]\nid = \"$folder\"\nname = \"${folder.replaceFirstChar(
            Char::uppercase,
        )}\"\n[[file]]\nid = \"$file\"\n" +
            "folder = \"$folder\"\nname = \"${file.replaceFirstChar(
                Char::uppercase,
            )}\"\nkind = \"document\"\ndate = \"1 May 2031\"\n" +
            "doc = \"$file\"\nvisibleFrom = \"always\"\n"

        fun lock(
            folder: String,
            asked: String,
        ) = "[[lock]]\nid = \"$folder\"\npad = { kind = \"digits\", length = 4, marks = [1, 2, 3] }\nminutes = 4\n" +
            "before = { folder = \"$folder\" }\nat = \"UNLOCK · $asked\"\nclues = ['hotspot(gate, plate)']\n" +
            "[[choice]]\nat = \"UNLOCK · $asked\"\ndeadline = 60\n[[choice.option]]\nat = \"The plate\"\n" +
            "targets = ['text(\"1232\")']\n[[choice.option]]\nat = \"Never\"\nonTimeout = true\n"
    }
}
