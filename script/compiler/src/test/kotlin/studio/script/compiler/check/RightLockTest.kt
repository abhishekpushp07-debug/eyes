package studio.script.compiler.check

import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.bind.story.ExamTitle
import studio.script.compiler.bind.story.errors
import kotlin.test.assertEquals

/** Scripts on which nobody stands still, though something lies behind a lock that he may leave shut. */
@Suppress("MagicNumber")
class RightLockTest {
    private fun assertRight(title: ExamTitle) = assertEquals(emptyList(), title.compile().errors.map { it.message })

    /** The base: a tool, so the answer has to be found. This one is refused rightly. */
    @Test
    fun `base is refused`() = assertEquals(1, tool().compile().errors.size)

    @Test
    fun `a card shows its answers`() {
        val title = tool().script("? FIND · What", "? What").bind("at = \"FIND · What", "at = \"What")
        assertRight(title)
    }

    /** The same picture lies in the shut album and in the chat, once she has sent it. */
    @Test
    fun `the picture was sent to him as well`() = assertRight(album().script(QUESTION, "$SENT$QUESTION"))

    @Test
    fun `album base is refused`() =
        assertEquals(
            listOf(
                "[[lock]] trips can have stayed shut here, and without it nobody gets on: ask this only where it was opened",
            ),
            album().script("! 11:05", "$SENT! 11:05").compile().errors.map {
                it.message
            },
        )

    /** This paper or that one. The other one lies open, so the shut garage takes nothing from him. */
    @Test
    fun `one paper of two is enough`() {
        assertRight(tool().bind(CAR, "'set(1 of file(cars), message(mine-nell, 10.00, \"The plate\"))'"))
        val either = "'grounds(file(cars) | message(mine-nell, 10.00, \"The plate\"))'"
        assertRight(case(either))
        assertEquals(1, case("'grounds(file(cars))'").compile().errors.size)
        val both = "'grounds(file(cars) | line(cars, 1), message(mine-nell, 10.00, \"The plate\"))'"
        assertEquals(1, case(both).compile().errors.size, "The other ground still wants something of the garage")
    }

    /** Whoever lays a case with nothing under it is answered too, and here any answer leads on. */
    @Test
    fun `a case that lacks its ground needs nothing from the garage`() =
        assertRight(
            case(
                "'grounds(file(cars))'",
            ).bind("tool = \"case\"\nresolve = \"retry\"", "tool = \"case\"\nresolve = \"commit\""),
        )

    private fun case(right: String) =
        tool()
            .script("? FIND · What", "? What")
            .bind("at = \"FIND · What stands\"", "at = \"What stands\"\npresent = \"tool\"\ntool = \"case\"")
            .bind("targets = [$CAR]", "targets = [$right]")
            .bind("targets = ['line(cars, 1)']", "targets = ['lacks(1)']")

    /** What was sent to somebody else's phone lies there. In his own hand he has only the shut album. */
    @Test
    fun `a picture on another phone does not open the album`() {
        val away = "# PHONE: Desk\n@ Kit and Nell\n$SENT# PHONE: Ash\n@ Nell\n"
        val title = album().bind("mine-nell, 10.05", "found-both, 10.05").script(QUESTION, "$away$QUESTION")
        assertEquals(listOf("trips"), title.compile().errors.map { it.message.split(' ')[1] })
    }

    @Test
    fun `whoever gave up is told by a flag of his own`() =
        assertRight(
            tool()
                .script(
                    "Not now.",
                    "Not now. {SHUT}",
                ).script(ASKED_LINES, "% IF -SHUT | It is open\n$ASKED_LINES% END\n"),
        )

    /** What he is asked lies open in the chat. That the shut folder holds it too, and opens only later, takes nothing from him. */
    @Test
    fun `one of two answers opens later`() {
        val asked = "? FIND · Whose is it?\n- [ok] Hers => Yes.\n- [x] His => No.\n"
        val bound =
            "[[choice]]\nat = \"FIND · Whose\"\nresolve = \"retry\"\n[[choice.option]]\nat = \"Hers\"\n" +
                "targets = [$OPEN, 'file(cars)']\n[[choice.option]]\nat = \"His\"\ntargets = ['text(\"his\")']\n"
        val title =
            tool()
                .script(
                    "? UNLOCK",
                    "$asked? UNLOCK",
                ).script(ASKED_LINES, "% IF OPEN | It is open\n$ASKED_LINES% END\n")
        assertRight(title.copy(bind = title.bind + bound))
    }

    /** She sends it when all is over. The lock is still what hides it now, and the writer reads which line to move. */
    @Test
    fun `a picture that comes after the question opens nothing`() {
        val title =
            album()
                .script(
                    ASKED_LINES,
                    "",
                ).script("? UNLOCK", "$ASKED_LINES? UNLOCK")
                .script("! 11:05", "$SENT! 11:05")
        val told = "trips hides the answer and opens only at e1.story line 8, ask this after it"
        assertEquals(listOf("[[lock]] $told"), title.compile().errors.map { it.message })
    }

    /**
     * Whoever comes here has opened the garage. The studio cannot follow so many flags, so it refuses nothing. It says that
     * it has not looked, for silence would read like a yes, and a release waits until the writer has.
     */
    @Test
    fun `a question that hangs on more flags than the studio follows is not refused`() {
        val many = "Not checked: this question hangs on 14 flags, more than the studio can follow"
        val way = "If it is meant, write '# MEANT: why' above it."
        val told = "[[lock]] $many. Is garage always open by then? $way"
        assertRight(manyFlags())
        assertEquals(listOf(Severity.WARNING to told), manyFlags().locks(release = false))
        assertEquals(listOf(Severity.ERROR to told), manyFlags().locks(release = true))
    }

    /** The way out that the warning names. Above another question it says nothing about this one. */
    @Test
    fun `the writer who has looked himself is heard`() {
        val meant = "# MEANT: he said yes each time\n"
        for (release in listOf(false, true)) {
            assertEquals(emptyList(), manyFlags().script(QUESTION, "$meant$QUESTION").locks(release))
            assertEquals(1, manyFlags().script("? Is it F1?", "$meant? Is it F1?").locks(release).size)
        }
        // What is sure to hold him for good has no way out.
        val sure = tool().script(QUESTION, "$meant$QUESTION")
        for (release in listOf(false, true)) assertEquals(Severity.ERROR, sure.locks(release).single().first)
    }

    private fun ExamTitle.locks(release: Boolean) =
        compile(release).problems.filter { it.message.startsWith("[[lock]]") }.map { it.severity to it.message }

    private fun manyFlags(): ExamTitle {
        val flags = (FIRST..MANY).map { "F$it" }
        val asked = flags.joinToString("") { "? Is it $it?\n- [ok] Yes => So be it. {$it}\n- [ok] No => So be it.\n" }
        val must =
            tool()
                .bind(
                    "deadline = 60\n",
                    "resolve = \"retry\"\n",
                ).bind("at = \"Never\"\nonTimeout = true\n", "at = \"Never\"\n")
        val on = "% IF ${flags.joinToString("+")} | He said yes each time\n"
        val apart = must.script("? UNLOCK", "$asked$on? UNLOCK").script(QUESTION, "% END\n$on$QUESTION")
        return apart.script("! 11:05", "% END\n! 11:05")
    }

    private fun tool() = ExamTitle(script = SCRIPT, bind = lock("folder", "garage") + ASKED + PAPERS)

    private fun album() =
        ExamTitle(
            script = SCRIPT.replace(" [photo]", ""),
            bind =
                (lock("album", "trips") + ASKED + PAPERS.replace("10.00, \"The plate\"", "10.05, \"Here\"") + ALBUM)
                    .replace("['hotspot(gate, plate)']", "[$OPEN]")
                    .replace("targets = ['file(cars)']", "targets = ['hotspot(gate, plate)']"),
        )

    private companion object {
        const val FIRST = 1
        const val MANY = 14
        const val QUESTION = "? FIND · What stands in front of the gate?"
        const val CAR = "'file(cars)'"
        const val OPEN = "'message(mine-nell, 10.00, \"The plate\")'"
        const val ASKED_LINES = "$QUESTION\n- [ok] The car => Nobody has moved it.\n- [x] The van => Look again.\n"
        const val SCRIPT = """
= EP 1 | The List | 9 May 2031 | A folder with a lock.
@ Nell
10:00 Nell: The plate of the car opens it. [photo]
? UNLOCK · What opens the garage?
- [ok] The plate => It opens. {OPEN}
- [x] Never mind => Not now.
$ASKED_LINES! 11:05 · Chats · One new message.
"""
        const val ASKED =
            "[[choice]]\nat = \"FIND · What stands\"\nresolve = \"retry\"\n[[choice.option]]\nat = \"The car\"\n" +
                "targets = ['file(cars)']\n[[choice.option]]\nat = \"The van\"\ntargets = ['line(cars, 1)']\n"
        const val REGION = "altLabel = \"A plate\""
        const val SENT = "10:05 Nell: Here it is. [photo]\n"
        const val ART = "[[art]]\nat = 'message(mine-nell, 10.05, \"Here\")'\nassets = [\"gate\"]\n"
        const val ALBUM =
            "[[photo]]\nasset = \"gate\"\nphone = \"mine\"\nalbum = \"trips\"\n" +
                "at = 'message(mine-nell, 10.05, \"Here\")'\n" +
                "[[photo]]\nasset = \"wall\"\nphone = \"mine\"\nalbum = \"trips\"\n[[album]]\nid = \"trips\"\nname = \"Trips\"\nphone = \"mine\"\n"
        const val PAPERS =
            "[[art]]\nat = 'message(mine-nell, 10.00, \"The plate\")'\nassets = [\"gate\"]\n" +
                "[[art.regions]]\nid = \"plate\"\nshape = \"rect\"\ncoords = [0.1, 0.1, 0.2, 0.2]\n" +
                "$REGION\n[[doc]]\nid = \"cars\"\ntemplate = \"typed\"\npages = [\"One line\"]\n"

        fun lock(
            kind: String,
            id: String,
        ) = "[[lock]]\nid = \"$id\"\npad = { kind = \"digits\", length = 4, marks = [1, 2, 3] }\nminutes = 4\n" +
            "before = { $kind = \"$id\" }\nat = \"UNLOCK · What\"\nclues = ['hotspot(gate, plate)']\n" +
            "[[choice]]\nat = \"UNLOCK · What\"\ndeadline = 60\n[[choice.option]]\nat = \"The plate\"\n" +
            "targets = ['text(\"1232\")']\n[[choice.option]]\nat = \"Never\"\nonTimeout = true\n"
    }
}
