package studio.script.compiler

import studio.script.compiler.ast.Item
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class LoweringTest {
    @Test
    fun comparesFirstSixtyLinesWithTheOpListing() {
        val root = Fixtures.repoRoot()
        val source = assertNotNull(ManifestReader.read(root.resolve("titles/tareekh")).getOrNull())
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val episode = tree.episodes.first()
        val result = Lowering.lower(source, tree, episode)
        val value = assertNotNull(result.getOrNull(), result.problemsOrEmpty().toString())
        val prefix =
            value.pack.ops
                .zip(value.sources.refs)
                .takeWhile { (_, ref) -> ref.line <= FIRST_RANGE }
        val listing =
            prefix.map { (op, ref) ->
                "${ref.line}\t${op::class.simpleName}${if (op is Op.Ask) " ${op.interaction}" else ""}"
            }
        assertEquals(Files.readAllLines(root.resolve("script/compiler/src/test/fixtures/lower-first60.tsv")), listing)
    }

    @Test
    fun neverEmitsBuilderNotesInMini() {
        val source =
            assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/mini")).getOrNull())
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        for (episode in tree.episodes) {
            val result = Lowering.lower(source, tree, episode)
            val pack =
                assertNotNull(
                    result.getOrNull(),
                    result.problemsOrEmpty().toString(),
                ).pack.encode().decodeToString()
            for (note in assertNotNull(
                episode.ast,
            ).items.filterIsInstance<Item.Note>()) {
                assertFalse(pack.contains(note.text))
            }
        }
    }

    private companion object {
        const val FIRST_RANGE = 60
    }
}
