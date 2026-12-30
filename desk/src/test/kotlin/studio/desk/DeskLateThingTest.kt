package studio.desk

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout
import studio.sim.DeskBook
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** She points at a paper that the player gets only after the question. The desk says so at once and shows no road. */
@Suppress("MagicNumber")
internal class DeskLateThingTest {
    @get:Rule val limit: Timeout = Timeout.seconds(60)

    @get:Rule val temporary = TemporaryFolder()

    private val hand by lazy { PenHand(temporary.newFolder().toPath()) }
    private val mini get() = hand.mini

    private fun late() {
        val files = mini.folder.resolve("files.toml")
        val gate = "{ episode = 1, anchor = 'event(\"Catalogue · Book returned by Ash\")' }"
        val text = Files.readString(files).replaceFirst("visibleFrom = \"always\"", "visibleFrom = $gate")
        Files.writeString(files, text)
    }

    private fun slip(line: Int) = """{"type":"paper","paper":"slip","line":$line}"""

    @Test
    fun anAnswerThatPointsAtSomethingHeGetsLaterIsNamed() {
        late()
        hand.desk.use { desk ->
            hand.touch("? FIND", "- [ok] hatch", slip(4))
            val line = mini.line("- [ok] hatch")
            val shut =
                "The answer on line $line cannot be given here yet: the player does not have what it points at"
            val written = desk.hand("write")
            assertEquals("Written. The title compiles. $shut", written.message)
            assertTrue(written.lines.answers.none { it.text == "hatch" }, "${written.lines.answers}")
            assertEquals(
                "No road leads to line $line: the answer on line $line points at something the player does not have " +
                    "by then. Bring it to him before that, or let the answer point at something else",
                desk.hand("go/${line.dec()}").message,
            )
            desk.hand("back")
            assertEquals(shut, desk.hand("forth").message)
            assertEquals("Taken back. The title compiles", desk.hand("undo").message)
            assertTrue(
                desk
                    .state()
                    .lines.answers
                    .any { it.text == "hatch" },
            )
        }
    }

    @Test
    fun theEveningAfterOneThatNobodyCanFinishSaysSo() {
        late()
        hand.desk.use { desk ->
            for ((answer, line) in listOf("- [ok] hatch" to 4, "- [x] missing" to 3)) {
                hand.touch("? FIND", answer, slip(line))
                desk.hand("write")
            }
        }
        val next = assertNotNull(DeskBook.open(mini.folder, 2).getOrNull())
        val words = "Nobody can play episode 1 to its end yet. This one begins as if somebody had"
        DeskClient(next).use { assertEquals(words, it.state().message) }
    }
}
