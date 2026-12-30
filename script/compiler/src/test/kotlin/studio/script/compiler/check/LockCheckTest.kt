package studio.script.compiler.check

import org.junit.Test
import studio.script.compiler.bind.story.DAY_BEFORE
import studio.script.compiler.bind.story.ExamTitle
import studio.script.compiler.bind.story.ExamTitle.Refusal
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Lines of the script.
class LockCheckTest {
    private val good = ExamTitle()

    private fun assertRefused(
        title: ExamTitle,
        text: String,
        line: String = ROW,
    ) = assertEquals(Refusal(line, "$ROW $text"), title.refusal())

    private fun pad(text: String) = good.bind("marks = [0, 1, 4, 7]", text)

    @Test
    fun `a lock and the question that asks for its code belong together`() {
        assertRefused(
            good.bind("at = \"UNLOCK\"\nclues", "at = \"Who asks\"\nclues"),
            "at is no question that wants a code, name one with tool = \"unlock\"",
        )
        val open = good.bind.substringBefore(ROW) + good.bind.substringAfter("She moved\")']\n")
        assertRefused(
            good.copy(bind = open),
            "is missing for this question, at = its words",
            "? UNLOCK · What opens it?",
        )
    }

    @Test
    fun `a door is there, and the phone with it lies in the player's hand`() {
        assertRefused(
            good.bind(DOOR, "before = { phone = \"mine\" }"),
            "phone mine does not lie in the player's hand at e1.story line 9",
        )
        assertRefused(
            good.bind(DOOR, "before = { phone = \"lost\" }"),
            "phone = \"lost\" is unknown, write one of mine, found",
        )
        assertRefused(
            good.bind(DOOR, "before = { folder = \"attic\" }"),
            "before = { folder = \"attic\" } is unknown, write one of garage",
        )
        assertRefused(
            good.bind(DOOR, "before = { album = \"work\" }"),
            "before = { album = \"work\" } is unknown, write one of trips",
        )
        val other =
            good
                .bind("name = \"Trips\"\nphone = \"found\"", "name = \"Trips\"\nphone = \"mine\"")
                .bind("phone = \"found\"\nalbum", "phone = \"mine\"\nalbum")
        assertRefused(
            other.bind(DOOR, "before = { album = \"trips\" }"),
            "phone mine does not lie in the player's hand at e1.story line 9",
        )
    }

    /** Its name stands in the list with a lock, once something lies in it. What it holds is still nobody's business. */
    @Test
    fun `the player has seen the name of what is closed`() {
        val garage = good.bind(DOOR, "before = { folder = \"garage\" }")
        ExamTitle.assertGood(garage)
        val late = "visibleFrom = { episode = 1, anchor = 'message(mine-nell, 11.00, \"Thank you\")' }"
        val files = garage.files.mapValues { it.value.replace("visibleFrom = \"always\"", late) }
        val text =
            "before is in no list yet when the question comes, so nobody looks for its code: " +
                "let one thing in it come earlier, the lock still hides it"
        assertRefused(garage.copy(files = files), text)
        val trips = good.bind(DOOR, "before = { album = \"trips\" }")
        ExamTitle.assertGood(trips)
        val row = "album = \"trips\"\n"
        assertRefused(trips.bind(row, row + "at = 'message(mine-nell, 11.00, \"Thank you\")'\n"), text)
    }

    @Test
    fun `fingers can enter every code of the question`() {
        assertRefused(good.bind("text(\"1407\")", "text(\"14070\")"), "the right answer has 5 keys, pad.length says 4")
        assertRefused(
            good.bind("text(\"1407\")", "text(\"14o7\")"),
            "no finger can enter the right answer on this digits lock",
        )
        assertRefused(
            good.bind("['text(\"1407\")']", "['text(\"1407\")', 'text(\"1470\")']"),
            "the right answers name 2 codes, one opens a lock",
        )
        assertRefused(
            good.bind("text(\"1111\")", "text(\"11\")"),
            "no finger can enter the code of a wrong answer, so nobody will ever give it",
        )
        assertRefused(
            good.bind("targets = ['text(\"1407\")']\n", ""),
            "no right answer is a code, write targets = ['text(\"...\")'] on that option",
        )
        val drawn =
            good
                .bind("kind = \"digits\", length = 4, marks = [0, 1, 4, 7]", "kind = \"pattern\", length = 4")
                .bind("text(\"1111\")", "text(\"1236\")")
        ExamTitle.assertGood(drawn.bind("text(\"1407\")", "text(\"1475\")").bind(CLUE, MORE))
        assertRefused(
            drawn.bind("text(\"1407\")", "text(\"1375\")").bind(CLUE, MORE),
            "no finger can enter the right answer on this pattern lock",
        )
    }

    /** A flag on the right option makes one answer the last, and nobody who writes a lock thinks of that. */
    @Test
    fun `a wrong code never ends the question`() {
        val flagged = good.script("=> It opens.", "=> It opens. {OPEN}")
        val once = "the first wrong code would end the question for good"
        assertRefused(flagged, "$once, write resolve = \"retry\" in its [[choice]]")
        ExamTitle.assertGood(
            flagged.bind("[[choice]]\nat = \"UNLOCK\"", "[[choice]]\nat = \"UNLOCK\"\nresolve = \"retry\""),
        )
        ExamTitle.assertGood(flagged.bind("targets = ['text(\"1111\")']\n", ""))
    }

    @Test
    fun `the right answer makes the marks and no others`() {
        assertRefused(pad("marks = [0, 1, 4, 9]"), "the glass shows 4 marks, the right answer makes only 3 of them")
        assertRefused(pad("marks = [0, 1, 1, 4]"), "the glass shows 4 marks, the right answer makes only 3 of them")
        assertRefused(
            pad("marks = [0, 1, 4]"),
            "the right answer uses 1 keys that marks does not name, name every key or none",
        )
    }

    @Test
    fun `a player has two clues, marks on the glass are one of them`() {
        val clean = pad("marks = []")
        assertRefused(clean, ONE_CLUE)
        assertRefused(
            clean.bind(CLUE, "$CLUE, $CLUE"),
            ONE_CLUE,
        )
        ExamTitle.assertGood(clean.bind(CLUE, MORE))
        assertRefused(
            good.bind("[$CLUE]", "[]"),
            ONE_CLUE,
        )
    }

    @Test
    fun `a clue is read on every road before the question`() {
        val question = "at e1.story line"
        assertRefused(
            good.bind(CLUE, "'message(mine-nell, 11.00, \"Thank\")'"),
            "clue 1 is not read on every road before the question $question 9",
        )
        val bag = "10:01 Nell: The bag is yours for a quarter of an hour.\n"
        val asked = "? Is it hers?\n- [ok] Yes => So be it. {HERS}\n- [ok] No => So be it.\n"
        val fork = good.script(bag, "$asked% IF HERS | She said so\n$bag% END\n")
        ExamTitle.assertGood(fork)
        assertRefused(
            fork.bind(CLUE, "'message(mine-nell, 10.01, \"The bag\")'"),
            "clue 1 is not read on every road before the question $question 14",
        )
        val inside =
            good
                .script(
                    bag,
                    "$asked% IF HERS | She said so\n$bag",
                ).script("? Who asks", "% END\n# PHONE: Desk\n@ Kit and Nell\n? Who asks")
        ExamTitle.assertGood(inside.bind(CLUE, "'message(mine-nell, 10.01, \"The bag\")'"))
    }

    /** Branches do not nest, so a longer visit is told in several with the same flag. */
    @Test
    fun `a clue behind a flag counts where the same flag leads on`() {
        val bag = "10:01 Nell: The bag is yours for a quarter of an hour.\n"
        val asked = "? Is it hers?\n- [ok] Yes => So be it. {HERS}\n- [ok] No => So be it.\n"
        val title =
            good
                .script(bag, "$asked% IF HERS | She said so\n$bag% END\n")
                .script("? UNLOCK", "% IF HERS | She said so\n? UNLOCK")
                .script("? Who asks", "% END\n? Who asks")
                .bind(CLUE, "'message(mine-nell, 10.01, \"The bag\")'")
        ExamTitle.assertGood(title)
        val text = "clue 1 is not read on every road before the question at e1.story line"
        val late = asked.replace("Is it hers?", "Is it really?")
        assertRefused(title.script("% END\n# PHONE", "% END\n$late# PHONE"), "$text 18")
        assertRefused(title.script("% IF HERS | She said so\n? UNLOCK", "% IF -HERS | No\n? UNLOCK"), "$text 15")
    }

    /** Four different marks are 24 codes. One in five is four tries: four minutes each, or sixteen for one. */
    @Test
    fun `less than a fifth of the codes can be tried`() {
        ExamTitle.assertGood(good)
        assertRefused(
            good.bind("minutes = 4", "minutes = 3"),
            "minutes = 3 allows 6 tries in 16 minutes, 4 at most, write 4",
        )
        assertRefused(
            pad("marks = [1, 1, 1, 7]").bind("text(\"1407\")", "text(\"1171\")"),
            "the marks leave 4 codes, one try is one too many, mark fewer keys",
        )
        val endless = good.bind("minutes = 4", "minutes = 1").bind("minutes = 16\n", "")
        ExamTitle.assertGood(endless.bind("onTimeout = true", ""))
    }

    @Test
    fun `nothing behind the lock was seen before`() {
        val before = good.copy(before = listOf(DAY_BEFORE to ""), script = good.script.replace("EP 1", "EP 2"))
        assertRefused(
            before.bind(DOOR, "before = { folder = \"garage\" }"),
            "cars lies behind this lock, but the player sees it from the beginning of episode 1",
        )
        val sent = good.bind(DOOR, "before = { album = \"trips\" }").bind("[[doc]]", ART)
        assertRefused(
            sent.script("fourteenth of July.", "fourteenth of July. [photo]"),
            "gate lies behind this lock, but the player sees it at e1.story line 4",
        )
    }

    /** Here the garage is opened by a file, by a pin and by a line, each time on the day before. */
    @Test
    fun `a file is seen from the moment that its own gate opens`() {
        val pinned = DAY_BEFORE.replace("! 20:05", "+ P01 | Old list | Cars of last year.\n! 20:05")
        val title =
            good
                .copy(before = listOf(pinned to ""), script = good.script.replace("EP 1", "EP 2"))
                .bind(DOOR, "before = { folder = \"garage\" }")
        for (gate in listOf("\"P01\"" to 5, "{ episode = 1, anchor = 'message(mine-nell, 20.00, \"Look\")' }" to 4)) {
            val files = good.files.mapValues { it.value.replace("\"always\"", gate.first) }
            val text = "cars lies behind this lock, but the player sees it at e1.story line ${gate.second}"
            assertRefused(title.copy(files = files), text)
        }
        val today = "{ episode = 2, anchor = 'message(mine-nell, 10.00, \"She\")' }"
        ExamTitle.assertGood(title.copy(files = good.files.mapValues { it.value.replace("\"always\"", today) }))
    }

    @Test
    fun `a picture that is sent after the question hides nothing and tells nothing`() {
        val sent = good.script("Thank you.", "Thank you. [photo]").bind("[[doc]]", PLATE)
        ExamTitle.assertGood(sent.bind(DOOR, "before = { album = \"trips\" }"))
        assertRefused(
            sent.bind(CLUE, "'hotspot(gate, plate)'"),
            "clue 1 is not read on every road before the question at e1.story line 9",
        )
    }

    /** Whoever has opened the phone finds the clue for the next lock in it, but not before it is there. */
    @Test
    fun `a clue for the second lock may lie behind the first`() {
        val asked = "? UNLOCK · What opens the garage?\n- [ok] The plate => It opens.\n- [x] Never mind => So be it.\n"
        val title =
            good
                .script("? What stands", "$asked? What stands")
                .script("Thank you.", "Thank you. [photo]")
                .bind("at = \"UNLOCK\"", "at = \"UNLOCK · What opens it\"")
                .bind("[[doc]]", "$SECOND$PLATE")
        ExamTitle.assertGood(title)
        val question = "at e1.story line 16"
        assertRefused(
            title.bind("album = \"trips\"\n", "album = \"trips\"\nat = 'message(mine-nell, 11.01, \"It was\")'\n"),
            "clue 1 is not read on every road before the question $question",
        )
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
        const val ONE_CLUE = "has 1 of 2 clues, name what tells the player the code, marks count as one"
        const val ROW = "[[lock]]"
        const val DOOR = "before = { phone = \"found\" }"
        const val CLUE = "'message(mine-nell, 10.00, \"She moved\")'"
        const val MORE = "$CLUE, 'message(mine-nell, 10.01, \"The bag\")'"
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
        const val ART = "[[art]]\nat = 'message(mine-nell, 10.00, \"She\")'\nassets = [\"gate\"]\n[[doc]]"
    }
}
