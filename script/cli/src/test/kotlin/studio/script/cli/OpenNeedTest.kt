package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The writer asks for a thing that the studio builds later. Tonight it plays as plain text, and no release goes out with it. */
@Suppress("MagicNumber")
class OpenNeedTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { IntakeEvening(temporary.newFolder("studio").toPath()) }

    private fun compile(vararg words: String): Pair<Int, String> {
        val out = ByteArrayOutputStream()
        val code = runCli(arrayOf("compile", "lamp", *words), evening.root, PrintStream(out))
        return code to out.toString(Charsets.UTF_8)
    }

    @Test
    fun aThingOfALaterPhasePlaysTonightAndStopsTheReleaseByItsNumber() {
        val answers = "- [ok] I sign. => Rue: Thank you.\n- [ok] No. => Rue: So be it."
        val sign = "? SIGN · Do you sign the plover paper?\n$answers"
        evening.file("RULES.md", "Tools: SIGN plea\n")
        evening.file("e1.txt", IntakeEvening.chapter(1, "@ Rue\n\n10:00 Rue: Read it first.\n$sign"))
        val (code, said) = evening.type("--play")
        assertEquals(SUCCESS, code, "$said")
        assertTrue(said.first().startsWith("It can be played tonight."), said.first())
        assertContains(said.first(), "1 thing plays as plain text.")
        val page = evening.root.resolve("build/reports/titles/lamp/intake.md").readText()
        assertContains(page, "| a paper to sign or to refuse (phase 70) | 1 | 1: 6 |")
        assertFalse("wonders" in page, "it is said once: $page")

        assertEquals(SUCCESS, compile().first)
        val (stopped, why) = compile("--release", "--out", "build/release")
        assertEquals(CONTENT_ERROR, stopped, why)
        val line = why.lines().filter { "STORY_NEED" in it }
        assertEquals(1, line.size, why)
        assertTrue("e1.txt:6" in line.single() && "70" in why, why)
        assertFalse(
            evening.root
                .resolve("build/release/lamp/title.pack")
                .toFile()
                .exists(),
        )
    }

    /** A stand-in lies in its place, so it plays. It still has to be painted. */
    @Test
    fun aStandInIsStillToBeMade() {
        evening.file(
            "e1.txt",
            IntakeEvening.chapter(1, "@ Rue\n\n10:00 Rue: [photo] The roof in the rain.\n10:01 ME: Hi."),
        )
        val missing = assertNotNull(evening.move().fits).toMake.single()
        val folder = evening.place.resolve("assets/img/e1").createDirectories()
        val picture = Fixtures.repoRoot().resolve("titles/_fixtures/box/box-front.webp")
        picture.copyTo(folder.resolve("${missing.id}.webp"))
        val record = folder.resolve("${missing.id}.asset.toml")
        record.writeText("licence = \"own work\"\nstand_in = true\n")
        assertEquals(
            listOf(missing.id),
            evening
                .move()
                .fits
                ?.toMake
                ?.map { it.id },
        )
        record.writeText("licence = \"own work\"\nstand_in = false\n")
        assertEquals(emptyList(), evening.move().fits?.toMake)
    }
}
