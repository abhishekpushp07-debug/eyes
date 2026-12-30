package studio.sim

import org.junit.Test
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.io.path.writeLines
import kotlin.io.path.writeText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The writer's own way: his files, compiled, and `studioc first`. */
internal class FirstChoiceGuardTest {
    /** Red here: a title lets a stranger wait, or stands still for a hand that opens and answers all it can. No words in a log. */
    @Test
    fun everyTitleThatAsksForItAsksInTime() {
        val root = Fixtures.repoRoot()
        val titles =
            Files.list(root.resolve("build/titles")).use { all -> all.map { it.fileName.toString() }.sorted().toList() }
        val late = titles.filter { assertNotNull(SimStudio(root).standard(it), it).late }
        assertTrue("p70" in titles && "mini" in titles)
        assertEquals(emptyList(), late, "Run studioc first <title>")
    }

    @Test
    fun oneLongLineTurnsItRedAndIsNamedFirstWithItsPlace() =
        copy { root, story ->
            assertFalse(assertNotNull(report(root)).late)
            val lines = story.readLines()
            val at = lines.indexOfFirst { "The book cart is empty" in it }
            story.writeLines(
                lines.mapIndexed { i, line ->
                    if (i ==
                        at
                    ) {
                        line + " The rain goes on and on.".repeat(LONG)
                    } else {
                        line
                    }
                },
            )
            val report = assertNotNull(report(root))
            assertTrue(report.late)
            val place = report.lines.indexOfFirst { "to the first question, the standard is at most 45 s" in it }
            assertContains(report.lines[place.inc()], "e1.story:${at.inc()}")
            assertContains(report.lines[place.inc()], "The rain goes on")
        }

    @Test
    fun withoutAStandardNothingIsLateAndWithoutATitleThereIsNoReport() =
        copy { root, story ->
            Files.delete(root.resolve("titles/mini/book/standard.toml"))
            story.writeLines(
                story.readLines().map {
                    it.replace(
                        "is empty.",
                        "is empty." + " The rain goes on.".repeat(LONG),
                    )
                },
            )
            val report = assertNotNull(report(root))
            assertFalse(report.late)
            assertEquals(listOf("Episode 1", "Episode 2"), report.lines.map { it.substringBefore(':') })
            assertNull(SimStudio(root).standard("nobody"))
        }

    private fun copy(check: (Path, Path) -> Unit) {
        val root = Files.createTempDirectory("guard")
        try {
            val title = root.resolve("titles/mini")
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(title.toFile())
            Files.createDirectories(title.resolve("book")).resolve("standard.toml").writeText("first = 45\n")
            check(root, title.resolve("seasons/s1/e1.story"))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun report(root: Path): StandardReport? {
        val source = assertNotNull(ManifestReader.read(root.resolve("titles/mini")).getOrNull())
        assertNotNull(Emitter.emit(source, root.resolve("build/titles")).getOrNull())
        return SimStudio(root).standard("mini")
    }

    private companion object {
        const val LONG = 60
    }
}
