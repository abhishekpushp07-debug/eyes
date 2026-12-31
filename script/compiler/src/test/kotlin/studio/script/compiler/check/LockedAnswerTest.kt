package studio.script.compiler.check

import org.junit.Test
import studio.script.compiler.bind.story.ExamTitle
import studio.script.compiler.bind.story.ExamTitle.Refusal
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An answer that lies behind a lock: one that opens after the question, and one that he can have left shut. */
class LockedAnswerTest {
    private val good = ExamTitle()

    private fun assertRefused(
        title: ExamTitle,
        text: String,
        line: String,
    ) = assertEquals(Refusal(line, "[[lock]] $text"), title.refusal())

    /** A title that is one phone has no name for it, and nobody hands it over. */
    @Test
    fun `an album of the only phone can be locked`() {
        val sent = "$PLATE\n$CARS".replace("11.00, \"Thank\"", "10.00, \"The plate\"")
        val album = "[[photo]]\nasset = \"wall\"\nalbum = \"trips\"\n[[album]]\nid = \"trips\"\nname = \"Trips\"\n"
        val asked = LEFT_SHUT.substring(LEFT_SHUT.indexOf("? FIND"), LEFT_SHUT.indexOf("! 11:05"))
        val title =
            ExamTitle(script = LEFT_SHUT.replace(asked, ""), bind = SECOND + album + sent, files = emptyMap())
                .bind("{ folder = \"garage\" }", "{ album = \"trips\" }")
                .bind("opens the garage\"\n[[choice.option]]", "opens the garage\"\ndeadline = 60\n[[choice.option]]")
        ExamTitle.assertGood(title)
    }

    @Test
    fun `no answer lies behind a lock that opens later`() {
        val question = "? FIND · Who drove?"
        val asked = "$question\n- [ok] Nobody => So be it.\n- [x] Leave it => So be it.\n"
        val early = good.script("? UNLOCK", "$asked? UNLOCK").bind("[[doc]]", "$DRIVER[[doc]]")
        val text = "glass hides the answer and opens only at e1.story line 12, ask this after it"
        assertRefused(early, text, question)
        assertRefused(early.bind(DOOR, "before = { folder = \"garage\" }"), text, question)
        ExamTitle.assertGood(early.bind(DOOR, "before = { album = \"trips\" }"))
        // On a card he presses the answer and gets on. The writer hears of it, and nothing is refused.
        val card = early.script(question, "? Who drove?").bind("at = \"FIND · Who", "at = \"Who")
        ExamTitle.assertGood(card)
        assertTrue(card.compile().problems.any { it.message == "[[lock]] $text" })
    }

    /** He may leave the folder shut. Then the next question must not want what lies in it, or he stands there for good. */
    @Test
    fun `no answer lies behind a lock that can have stayed shut`() {
        val stuck = "garage can have stayed shut here, and without it nobody gets on: ask this only where it was opened"
        val question = "? FIND · What stands in front of the gate?"
        val sent = "$PLATE\n$CARS".replace("11.00, \"Thank\"", "10.00, \"The plate\"")
        val title =
            ExamTitle(script = LEFT_SHUT, bind = SECOND + WANTS + sent)
                .bind("opens the garage\"\n[[choice.option]]", "opens the garage\"\ndeadline = 60\n[[choice.option]]")
        assertRefused(title, stuck, question)
        val asked = LEFT_SHUT.substring(LEFT_SHUT.indexOf(question), LEFT_SHUT.indexOf("! 11:05"))
        ExamTitle.assertGood(title.script(asked, "% IF OPEN | It is open\n$asked% END\n"))
        // Whoever has to open it before the story goes on has opened it here.
        val opened = title.bind("deadline = 60\n", "resolve = \"retry\"\n")
        ExamTitle.assertGood(opened.bind("at = \"Never\"\nonTimeout = true\n", "at = \"Never\"\n"))
        // One answer is enough here, and the wrong one lies in no folder.
        val once = title.bind("What stands\"\nresolve = \"retry\"", "What stands\"\nresolve = \"commit\"")
        ExamTitle.assertGood(once.bind("at = \"The van\"\ntargets = ['line(cars, 1)']", "at = \"The van\""))
        // Behind a wrong answer the story goes on, but here it lies in the same folder.
        assertRefused(once, stuck, question)
    }

    private companion object {
        const val LEFT_SHUT = """
= EP 1 | The List | 9 May 2031 | A folder with a lock.
@ Nell
10:00 Nell: The plate of the car opens it. [photo]
? UNLOCK · What opens the garage?
- [ok] The plate => It opens. {OPEN}
- [x] Never mind => Not now.
? FIND · What stands in front of the gate?
- [ok] The car => Nobody has moved it.
- [x] The van => Look again.
! 11:05 · Chats · One new message.
"""
        const val CARS = "id = \"cars\"\ntemplate = \"typed\"\npages = [\"One line\"]\n"
        const val WANTS =
            "[[choice]]\nat = \"FIND · What stands\"\nresolve = \"retry\"\n[[choice.option]]\nat = \"The car\"\n" +
                "targets = ['file(cars)']\n[[choice.option]]\nat = \"The van\"\ntargets = ['line(cars, 1)']\n"
        const val DRIVER =
            "[[choice]]\nat = \"FIND · Who drove\"\n[[choice.option]]\nat = \"Nobody\"\ntargets = ['file(cars)']\n" +
                "[[choice.option]]\nat = \"Leave\"\nonTimeout = true\n"
        const val SECOND =
            "[[lock]]\nid = \"garage\"\npad = { kind = \"digits\", length = 4, marks = [1, 2, 3] }\nminutes = 4\n" +
                "before = { folder = \"garage\" }\nat = \"UNLOCK · What opens the garage\"\n" +
                "clues = ['hotspot(gate, plate)']\n[[choice]]\nat = \"UNLOCK · What opens the garage\"\n" +
                "[[choice.option]]\nat = \"The plate\"\ntargets = ['text(\"1232\")']\n" +
                "[[choice.option]]\nat = \"Never\"\nonTimeout = true\n"
        const val PLATE =
            "[[art]]\nat = 'message(mine-nell, 11.00, \"Thank\")'\nassets = [\"gate\"]\n" +
                "[[art.regions]]\nid = \"plate\"\nshape = \"rect\"\ncoords = [0.1, 0.1, 0.2, 0.2]\naltLabel = \"A plate\"\n[[doc]]"
        const val DOOR = "before = { phone = \"found\" }"
    }
}
