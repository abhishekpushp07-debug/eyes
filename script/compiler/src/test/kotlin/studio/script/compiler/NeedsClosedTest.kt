package studio.script.compiler

import org.junit.Test
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.NeedsClosed
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Three episodes come in one evening while the rest of the season is still being written. */
@Suppress("MagicNumber") // Numbers of episodes.
internal class NeedsClosedTest : WaitsForSample() {
    private fun title(rows: String = ROWS) =
        SmallTitle(
            "$START\n$LOST\n${ask("RADAR")}",
            "$START\n${ask("SIREN")}\n${ask("LAMP")}",
            "$START\n${ask("DOOR")}",
        ).apply {
            bind(FIRST, WHERE)
            tools("tools = { ", "tools = { FIND=\"search\", ")
            val book = Files.createDirectories(source.titleDir.resolve("book"))
            Files.writeString(book.resolve("needs.toml"), rows)
        }

    private fun SmallTitle.held(episodes: IntRange): List<String> {
        val read = assertNotNull(ManifestReader.read(source.titleDir).getOrNull())
        return NeedsClosed.problems(read, SeasonId("s1"), episodes).map {
            "${it.severity} ${it.ref?.file}:${it.ref?.line}: ${it.message}".replace("seasons/s1/", "")
        }
    }

    /** Bound and plain with a reason pass. Plain without a reason and open are named, each where it is mended. */
    @Test
    fun ofFourNeedsTwoPassAndTwoAreNamed() {
        assertEquals(emptyList(), title().held(1..1))
        val (reason, open) = title().held(1..2)
        assertContains(reason, "ERROR book/needs.toml:6: Say in three words or more why this stays plain text")
        assertContains(open, "ERROR e2.story:7: Nobody builds this yet: prompt LAMP")
        assertEquals(2, title().held(1..2).size)
    }

    /** What is not here yet is nobody's fault this evening. */
    @Test
    fun onlyTheEpisodesOfTheRangeAreAsked() {
        assertEquals(listOf("DOOR"), title().held(3..3).map { it.substringAfter("prompt ").substringBefore('.') })
        assertEquals(3, title().held(1..3).size)
        // A wrong row for the second episode does not hold the third one back.
        val stray = "$ROWS[[need]]\nwhat = \"prompt NOBODY\"\nmet = \"later\"\n"
        assertEquals(1, title(stray).held(3..3).size)
    }

    @Test
    fun anEpisodeThatDoesNotExistIsNeverSettled() {
        for ((range, said) in listOf(3..5 to "Season s1 has no episode 4, 5", 9..9 to "Season s1 has no episode 9")) {
            assertEquals(listOf("ERROR title.toml:1: $said"), title().held(range))
        }
        assertEquals(1, title().held(2..1).count { it.startsWith("${Severity.ERROR}") })
    }

    /** Half a story says nothing about needs, and nothing said is not the same as settled. */
    @Test
    fun aTitleThatDoesNotCompileIsNotSettled() {
        val broken = title("[[need]]\nmet = \"never\"\n")
        assertTrue(broken.held(1..1).single().startsWith("ERROR book/needs.toml:2: "))
    }

    private fun ask(word: String) =
        "? $word · Where is it?\n- [ok] North => Tove: \"Fine.\"\n- [x] South => Tove: \"No.\""

    private companion object {
        const val START = "@ Tove\n06:05 Tove: The key is gone"
        const val ROWS =
            "[[need]]\nwhat = \"prompt RADAR\"\nmet = \"text\"\n$SIGNED[[need]]\nwhat = \"prompt SIREN\"\nmet = \"text\"\n"
    }
}
