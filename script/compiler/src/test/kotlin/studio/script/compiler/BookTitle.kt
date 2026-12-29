package studio.script.compiler

import studio.kernel.Severity
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A title of `titles/_fixtures` checked whole, and [input] as the rules of the studio get it. */
internal class BookTitle(
    id: String,
) {
    val source: TitleSource =
        assertNotNull(
            ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures").resolve(id)).getOrNull(),
            id,
        )

    val checked: CheckedSeason =
        checkSeason(source, source.manifest.seasons.single()).also { season ->
            assertEquals(emptyList(), season.problems.filter { it.severity == Severity.ERROR })
        }

    val input: SeasonInput = SeasonInput(source, checked.tree, checked.episodes, checked.books)
}
