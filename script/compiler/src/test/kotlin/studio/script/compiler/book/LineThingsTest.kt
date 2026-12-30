package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.book.AskedEvening.ASK
import studio.script.compiler.book.AskedEvening.DAY
import studio.script.compiler.book.AskedEvening.DESK
import studio.script.compiler.book.AskedEvening.FORK
import studio.script.compiler.book.AskedEvening.LEAVES
import studio.script.compiler.book.AskedEvening.NIGHT
import studio.script.compiler.book.AskedEvening.asked
import studio.script.compiler.book.AskedEvening.reply
import studio.script.compiler.book.AskedEvening.span
import studio.script.compiler.book.BookPapersTest.Companion.fact
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The compiler lays on the line what the engine lays there for whoever keeps it all, and at the same minute. */
internal class LineThingsTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** Kept after the change it is a message of that minute, so she was there. */
    @Test
    fun whoChangesAMessageSpeaksASecondTime() {
        val changed = "$LEAVES\n* 21:20 · Nell changed it to \"I am leaving.\"\n$NIGHT"
        assertContains(temp.asked(changed, span("21:10", "21:29")).single(), "a message of 21:20 (e1 line 5) fills it")
        assertEquals(emptyList(), temp.asked(changed, span("21:20", "21:29")))
        // Where the line names nobody, the table of changes says whose message it was.
        val nameless = changed.replace("Nell changed", "Somebody changed")
        assertEquals(emptyList(), temp.asked(nameless, span("21:10", "21:29")))
        val row = "[[edit]]\nat = 'event(\"21:20 · Somebody changed\")'\nof = 'message(nell, 21:10, \"I am\")'\n"
        assertContains(temp.asked(nameless, span("21:10", "21:29"), binding = row).single(), "fills it")
    }

    /** What she says to an answer has the minute that his phone shows then, and a branch may have moved it. */
    @Test
    fun aReplyHasTheMinuteOfTheRoadHeCameBy() {
        val fork = "$FORK\n@ GROUP · Night Desk\n21:15 Kit: So?\n% IF MILL | the lane\n21:20 Kit: And?\n% END"
        val lines = "$LEAVES\n$fork\n@ Nell\n${ASK.replace("[ok] Say", "[x] Say")}\n$NIGHT"
        val (told) = temp.asked(lines, span("21:15", "21:29"), binding = reply("retry"))
        assertContains(told, "not everybody can find that")
        assertContains(told, "For example: e1 line 5 > The mill")
        val (other) = temp.asked(lines, span("21:20", "21:29"), binding = reply("retry"))
        assertContains(other, "For example: e1 line 5 > The hut")
        // Whoever is asked on that road alone has only that minute.
        val there = lines.replace(NIGHT, "% IF MILL | the lane\n$NIGHT")
        assertEquals(emptyList(), temp.asked(there, span("21:20", "21:29"), binding = reply("retry"), after = "% END"))
        val gone = temp.asked(there, span("21:15", "21:29"), binding = reply("retry"), after = "% END")
        assertContains(gone.single(), "nobody can find that")
    }

    /** Left open, a question is answered where the story waits for him, and there his phone shows a later minute. */
    @Test
    fun whatIsAnsweredLaterIsSaidLater() {
        val lines = "$LEAVES\n$ASK\n21:20 ME: Are you there?\n21:21 ME: Hello?\n$NIGHT"
        assertEquals(emptyList(), temp.asked(lines, span("21:10", "21:29")))
        val (told) = temp.asked(lines, span("21:10", "21:29"), binding = reply("optional"))
        assertContains(told, "a message of 21:20 (e1 line 5) fills it")
    }

    /** The last branch he came through sets the minute, and no other line does. */
    @Test
    fun onlyTheLastLineBeforeAReplySetsItsMinute() {
        val reply = "@ Nell\n${ASK.replace("[ok] Say", "[x] Say")}"
        val retry = reply("retry")
        val twice = "@ GROUP · Night Desk\n21:12 Kit: So?\n${mill("21:15 Kit: And?")}\n${mill("21:20 Kit: Well?")}"
        val there = "$LEAVES\n$FORK\n$twice\n$reply\n$NIGHT\n% IF MILL | the lane"
        assertEquals(emptyList(), temp.asked(there, span("21:10", "21:20"), binding = retry, after = "% END"))
        val behind = "@ GROUP · Night Desk\n${mill("21:15 Kit: And?")}\n21:20 Kit: Well?"
        val lines = "$LEAVES\n$FORK\n$behind\n$reply\n$NIGHT"
        assertEquals(emptyList(), temp.asked(lines, span("21:20", "21:29"), binding = retry))
        // Here she answers only when the silence is over.
        val desk = "@ GROUP · Night Desk"
        val branch = "${mill("@ Nell\n$NIGHT")}\n$desk\n${mill("21:40 Kit: And?")}"
        val over = "$desk\n21:15 Kit: So?\n$branch\n$reply\n% IF MILL | the lane"
        val late = temp.asked("$LEAVES\n$FORK\n$over", span("21:10", "21:29"), binding = retry, after = "% END")
        assertEquals(emptyList(), late)
    }

    /** He answers where the story waits for him, before the question that asks for the silence, and by the clock of then. */
    @Test
    fun whatIsPutOffIsNotSaidAtAnyMinute() {
        val open = reply("optional")
        val lamps = "* 21:20 · The lamps go out."
        assertEquals(emptyList(), temp.asked("$LEAVES\n$ASK\n$lamps\n$NIGHT", span("21:10", "21:29"), binding = open))
        val branch = "$FORK\n$ASK\n${mill("* 21:15 · The lamps go out.")}\n21:20 Nell: Wait.\n21:21 ME: Hello?"
        assertEquals(emptyList(), temp.asked("$LEAVES\n$branch\n$NIGHT", span("21:10", "21:20"), binding = open))
        val book = DESK + fact("pin(P01)", "who = \"nell\"\nat = \"$DAY · 21:45\"")
        val lines = "$LEAVES\n+ P01 | Tram ticket | Stamped at 21.45.\n$NIGHT\n$ASK"
        val after = "21:33 ME: Are you there?\n21:34 ME: Hello?"
        assertEquals(emptyList(), temp.asked(lines, span("21:29", "21:45"), binding = open, after = after, book = book))
    }

    private fun mill(line: String) = "% IF MILL | the lane\n$line\n% END"
}
