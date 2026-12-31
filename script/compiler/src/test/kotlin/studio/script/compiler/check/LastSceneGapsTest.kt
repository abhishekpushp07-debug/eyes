package studio.script.compiler.check

import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.shown
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Last scenes that look like one in the file and give him nothing on the phone. */
internal class LastSceneGapsTest {
    /** The heading alone opens a chat in which nobody writes. */
    @Test
    fun aHeadingAloneIsNoLastScene() {
        val found = scene("").faults()
        assertEquals(
            listOf("endings.toml:17 \"In a museum\" is only a name here"),
            found.map {
                it.substringBefore(": the last")
            },
        )
    }

    /** A question speaks of things as well as a message does. */
    @Test
    fun whatHeIsAskedAboutHeMayNeverHaveFound() {
        val asked =
            "$SAID? Is the late ticket still in your pocket?\n- [ok] It is => Good.\n- [ok] It is not => Good.\n"
        val title = scene(asked).change(THIRD, "! 21:15" to "% IF BUS | He takes the bus\n$TICKET% END\n! 21:15")
        val found = title.season().problems.single { "may never have found" in it.message }
        assertContains(found.shown(), "e4.story:20 The last scene of \"In a museum\" speaks of \"The late ticket\"")
        assertEquals(Severity.WARNING, found.severity)
    }

    /** Weeks later he gets the ticket. On the last evening his touch still opens nothing. */
    @Test
    fun whatComesInTheEpilogueIsNotInHisHandYet() {
        val room =
            "[[place]]\npin = \"P04\"\nid = \"garage\"\nlabel = \"The garage\"\n" +
                "names = [{ id = \"board\", label = \"Board\", opens = \"pin(P03)\" }]\n"
        val title =
            scene("$SAID+ P04 | The garage | Here it stands.\n")
                .change("seasons/s1/e5.story", "! 09:40" to "$TICKET! 09:40")
                .write("seasons/s1/e4.bind.toml", room)
        assertEquals(listOf(""), title.faults())
    }

    /** Eight seconds, and then the question is gone. */
    @Test
    fun aQuestionThatRunsOutProbe() {
        val asked = "$SAID? Will you come and see it?\n- [ok] I will => Good.\n- [ok] I will not => Good.\n"
        val clock = "[[choice]]\nat = \"Will you come\"\nresolve = \"commit\"\ndeadline = 8\n"
        assertEquals(listOf(""), scene(asked).write("seasons/s1/e4.bind.toml", clock).faults())
    }

    /** What Lodd's scene on the last evening holds. */
    private fun scene(rows: String) = WrittenTitle("p73").change("seasons/s1/e4.story", SAID to rows)

    private companion object {
        const val THIRD = "seasons/s1/e3.story"
        const val TICKET = "+ P03 | The late ticket | Stop four, 23.40.\n"
        const val SAID =
            "23:44 Lodd: My mother says they will keep the bus. In a museum, with your letter beside it.\n"
    }
}
