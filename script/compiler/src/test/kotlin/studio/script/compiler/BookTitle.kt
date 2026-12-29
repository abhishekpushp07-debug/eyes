package studio.script.compiler

import studio.kernel.Severity
import studio.script.compiler.bind.LedgerBook
import studio.script.compiler.bind.LedgerReader
import studio.script.compiler.bind.WatchReader
import studio.script.compiler.bind.WatchRow
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonTree
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A title of `titles/_fixtures` with its season and its books, as a check or a lowering gets them. */
internal class BookTitle(
    id: String,
) {
    private val root: Path = Fixtures.repoRoot().resolve("titles/_fixtures").resolve(id)

    val source: TitleSource = assertNotNull(ManifestReader.read(root).getOrNull(), id)

    val season: SeasonTree =
        bindSeason(source, source.manifest.seasons.single(), strict = false).also { tree ->
            assertEquals(emptyList(), tree.problems.filter { it.severity == Severity.ERROR })
        }

    val watch: List<WatchRow> by lazy {
        val read = book("watch").flatMap { WatchReader(it, source.cast, season).read() }
        assertNotNull(read.getOrNull(), read.toString())
    }

    val ledger: LedgerBook by lazy {
        val read = book("ledger").flatMap { LedgerReader(it, source.cast, season).read() }
        assertNotNull(read.getOrNull(), read.toString())
    }

    private fun book(name: String) = TomlSource.read(root.resolve("book/$name.toml"))
}
