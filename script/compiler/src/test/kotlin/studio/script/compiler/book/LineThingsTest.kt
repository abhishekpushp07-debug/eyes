package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.book.AskedEvening.LEAVES
import studio.script.compiler.book.AskedEvening.NIGHT
import studio.script.compiler.book.AskedEvening.asked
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
}
