package studio.script.compiler

import studio.script.compiler.ast.Item
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.ReviewSheet
import studio.script.compiler.resolve.SeasonAssembler
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ReviewSheetTest {
    @Test
    fun bothWriterSheetsContainOnlyShortCellsAndBoundedPrompts() {
        val root = Fixtures.repoRoot()
        val source = assertNotNull(ManifestReader.read(root.resolve("titles/tareekh")).getOrNull())
        val season = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val folder = root.resolve("build/reports/titles/${source.manifest.id}")
        val episode = assertNotNull(season.episodes.first().ast)
        val first = episode.items.filterIsInstance<Item.Choice>().first()
        ReviewSheet.write(source, season, folder, setOf(first.ref))
        val changed = Files.readAllLines(folder.resolve("review.csv")).drop(HEADER)
        assertEquals(ONE, changed.count { it.endsWith("\"true\"") })
        ReviewSheet.write(source, season, folder)
        val rows = Files.readAllLines(folder.resolve("review.csv")).drop(HEADER)
        val beats = Files.readAllLines(folder.resolve("beats-review.csv")).drop(HEADER)
        assertEquals(CHOICES, rows.size)
        assertEquals(FOREIGN, beats.size)
        for (line in rows + beats) {
            val cells = line.removeSurrounding("\"").split("\",\"").map { it.replace("\"\"", "\"") }
            assertTrue(cells.all { it.length <= LIMIT })
            assertTrue(
                cells
                    .dropLast(ONE)
                    .last()
                    .split(' ')
                    .size <= WORDS,
            )
            assertEquals("false", cells.last())
        }
    }

    private companion object {
        const val HEADER = 1
        const val ONE = 1
        const val CHOICES = 90
        const val FOREIGN = 14
        const val LIMIT = 60
        const val WORDS = 6
    }
}
