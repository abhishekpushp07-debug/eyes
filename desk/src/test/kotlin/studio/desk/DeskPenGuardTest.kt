package studio.desk

import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The pen writes one file and no other, only what was shown, and never over the work of somebody else. */
@Suppress("MagicNumber")
internal class DeskPenGuardTest {
    @get:Rule val limit: Timeout = Timeout.seconds(60)

    @get:Rule val temporary = TemporaryFolder()

    private val hand by lazy { PenHand(temporary.newFolder().toPath()) }
    private val mini get() = hand.mini
    private val desk get() = hand.desk

    @After
    fun close() = desk.close()

    @Test
    fun onlyTheBindingFileOfTheEpisodeIsEverWritten() {
        val before = mini.all()
        val beside = Files.writeString(mini.home.resolve("titles/other.bind.toml"), "of another title")
        hand.touch("? DIFF", "- [ok] Hatch 104", box())
        desk.hand("write")
        hand.touch("? DIFF", "- [x] Cart B", box("Cart B", "[[0.58,0.4],[0.88,0.8]]"))
        desk.hand("write")
        val after = mini.all()
        assertEquals(before.keys, after.keys)
        assertEquals(setOf("seasons/s1/e1.bind.toml"), before.keys.filterTo(mutableSetOf()) { before[it] != after[it] })
        assertEquals("of another title", Files.readString(beside))
        assertEquals(
            listOf("mini", "other.bind.toml"),
            Files.list(mini.home.resolve("titles")).use { files ->
                files.map { "${it.fileName}" }.sorted().toList()
            },
        )
    }

    @Test
    fun aLinkThatLeadsOutOfTheTitleIsNotFollowed() {
        val outside = Files.writeString(mini.home.resolve("outside.toml"), mini.text())
        hand.touch("? DIFF", "- [ok] Hatch 104", box())
        Files.delete(mini.binding)
        Files.createSymbolicLink(mini.binding, outside)
        desk.press("write")
        assertContains(desk.settled().message, "e1.bind.toml is no file of this title")
        val season = mini.binding.parent
        val moved = mini.home.resolve("elsewhere")
        Files.delete(mini.binding)
        Files.move(season, moved)
        Files.copy(outside, moved.resolve("e1.bind.toml"))
        Files.createSymbolicLink(season, moved)
        desk.press("write")
        assertContains(desk.settled().message, "s1 lies outside the title")
        assertEquals(Files.readString(outside), Files.readString(moved.resolve("e1.bind.toml")))
    }

    @Test
    fun aFileThatHasChangedOnDiskIsNotWrittenOver() {
        hand.touch("? DIFF", "- [ok] Hatch 104", box())
        val edited = "# Somebody was here\n" + mini.text()
        Files.writeString(mini.binding, edited)
        val refused = desk.hand("write")
        assertContains(refused.message, "Nothing was written, because the file has changed on disk since you pointed")
        assertEquals(edited, mini.text())
        assertEquals(listOf("hotspot(return-gate, hatch-104)") to "", refused.words(), "It is laid out once more")
        assertEquals("Written. The title compiles", desk.hand("write").message)
        assertTrue(mini.text().startsWith("# Somebody was here\n"))
        // Undo does not guess either: here somebody rewrote what the hand had written.
        val again = mini.text().replace("hatch-104", "hatch-105")
        Files.writeString(mini.binding, again)
        assertContains(desk.hand("undo").message, "The file has changed here or above since. Nothing was written")
        assertEquals(again, mini.text())
    }

    @Test
    fun aRefusalIsSaidInTheWordsOfTheStudioAndNothingIsWritten() {
        hand.touch("? DIFF", "- [ok] Hatch 104", box())
        desk.hand("write")
        val text = mini.text()
        val film = { from: Int, to: Int, clip: String -> """{"type":"film","clip":"$clip","from":$from,"to":$to}""" }
        val refusals =
            listOf(
                box("Bell", "[[0.6,0.6],[0.62,0.62]]") to "A thumb needs 48 by 48",
                box("Bell", "[[0.2,0.3],[0.5,0.6]]") to "This lies over the place 'Hatch 104'",
                box(" ") to "Give the place a name to read aloud",
                box("Bell", "[]") to "This place has no region",
                box(picture = "../../title") to "Bind the picture '../../title' to its message first",
                film(60, 120, "hall") to "This clip has 120 frames",
                film(-1, 4, "hall") to "A clip begins with frame 0",
                film(1, 4, "hall, 3) or (x") to "This title has no such clip",
                """{"type":"paper","paper":"slip","line":9}""" to "This paper has 4 lines",
                """{"type":"paper","paper":"slip","line":1,"words":"hatch"}""" to "These words do not stand in line 1",
            )
        for ((on, words) in refusals) {
            val view = hand.touch("? DIFF", "- [x] Cart B", on)
            assertContains(view.words().second, words)
            assertEquals("", desk.hand("write").message)
            assertEquals(text, mini.text())
        }
    }

    @Test
    fun aNameIsNeverMoreThanAName() {
        val name = "\"]\\n[[pin]]\\nid = \"P09\"\\n'''\\u0007 <b>x</b>"
        val view = hand.touch("? DIFF", "- [ok] Hatch 104", box(name.replace("\"", "\\\"")))
        assertEquals("", view.words().second)
        assertEquals("Written. The title compiles", desk.hand("write").message)
        assertTrue(mini.text().lines().none { it.startsWith("[[pin]]") || it.startsWith("id = \"P09\"") }, mini.text())
        val spot =
            assertNotNull(
                desk
                    .state()
                    .lines.pen.table,
            ).pictures
                .single { it.ready }
                .spots
                .single()
        assertEquals("\"]\n[[pin]]\nid = \"P09\"\n'''\u0007 <b>x</b>", spot.name)
    }

    @Test
    fun aTitleThatNoLongerCompilesSaysWhyAndUndoMendsIt() {
        hand.touch("? DIFF", "- [ok] Hatch 104", box(picture = "return-slip"))
        val broken = desk.hand("write")
        val words = Regex("Written. The title does not compile now: Wrong tapped image \\(e1.bind.toml, line [0-9]+\\)")
        assertTrue(words.matches(broken.message), broken.message)
        assertEquals("Taken back. The title compiles", desk.hand("undo").message)
    }
}
