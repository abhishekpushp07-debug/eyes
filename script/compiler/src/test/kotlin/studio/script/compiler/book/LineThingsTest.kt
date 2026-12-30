package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.book.AskedEvening.ASK
import studio.script.compiler.book.AskedEvening.FORK
import studio.script.compiler.book.AskedEvening.LEAVES
import studio.script.compiler.book.AskedEvening.NIGHT
import studio.script.compiler.book.AskedEvening.asked
import studio.script.compiler.book.AskedEvening.reply
import studio.script.compiler.book.AskedEvening.span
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
}
