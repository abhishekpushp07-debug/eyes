package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The faults of a fixture after somebody has changed [edits] in one of its files: its code, its line and its message. */
internal fun faultsAfter(
    id: String,
    file: String,
    vararg edits: Pair<String, String>,
): List<Problem> {
    val root = Files.createTempDirectory("changed-title")
    try {
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/$id")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val path = root.resolve(file)
        val text =
            edits.fold(Files.readString(path)) { all, (old, new) ->
                check(old in all) { "Not in $file: $old" }
                all.replaceFirst(old, new)
            }
        Files.writeString(path, text)
        val source = assertNotNull(ManifestReader.read(root).getOrNull(), id)
        val season = checkSeason(source, source.manifest.seasons.single())
        return season.problems.filter { it.severity == Severity.ERROR }
    } finally {
        root.toFile().deleteRecursively()
    }
}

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
