package studio.script.compiler

import studio.kernel.Fold
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.Placeholders
import studio.script.compiler.emit.SpoilerScan
import studio.script.compiler.emit.digest
import studio.script.compiler.read.ManifestReader
import studio.script.model.CatalogEntry
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class SpoilerScanTest {
    @Test fun releaseScansEveryPackAndRejectsALeakByLocationOnly() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val season = checkSeason(source, source.manifest.seasons.single())
        val assets = AssetManifest.collect(source)
        val pending = assertNotNull(Placeholders.resolve(source, season, assets).getOrNull())
        val refs = pending.flatMap { it.header.assetRefs }
        // Supply test-only media records. No production asset or development placeholder is shipped.
        val files = refs.map { mockAsset(it.id, it.kind) } + assets.missing.map { mockAsset(it, "image") }
        val supplied = AssetManifest(files, emptySet(), emptyList())
        val rules = Path.of("build/private-rules")
        val result = Emitter.prepare(source, CompileOptions(release = true), supplied, rules)
        val findings = result.compilation.problems.map { it.code to it.ref }
        assertEquals(PACKS, result.files.size, findings.toString())
        val title = assertNotNull(TitlePack.decode(result.files.getValue(TITLE)).getOrNull())
        assertTrue(title.release)
        val note =
            season.tree.episodes
                .flatMap { it.notes.notes }
                .first { Fold.normalize(it.text).length >= MINIMUM }
        val leak = title.copy(lexicon = title.lexicon + ("test" to note.text)).encode()
        val hits = SpoilerScan.check(source, result.seasons, mapOf(TITLE to leak), true, rules)
        assertTrue(hits.any { it.code == ProblemCode.PACK_PRIVATE_TEXT && it.ref == note.ref && TITLE in it.message })
        assertTrue(hits.none { note.text in it.message })
    }

    @Test fun branchWordingReusedByAChoiceIsStillPrivateElsewhere() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val season = checkSeason(source, source.manifest.seasons.single())
        val items = season.tree.episodes.flatMap { it.ast?.items.orEmpty() }
        val prompts = items.filterIsInstance<Item.Choice>().map { it.prompt }
        val branch =
            items.filterIsInstance<Item.BranchOpen>().first { branch ->
                val key = Fold.normalize(branch.description)
                key.length >= MINIMUM && prompts.any { key in Fold.normalize(it) }
            }
        val prompt = prompts.first { Fold.normalize(branch.description) in Fold.normalize(it) }
        val title =
            TitlePack(
                source.manifest,
                source.cast,
                emptyMap(),
                CatalogEntry.from(source.manifest),
                emptyMap(),
                emptyMap(),
                true,
            )
        for (leaked in listOf(branch.description, prompt)) {
            val bytes = title.copy(lexicon = mapOf("prompt" to leaked)).encode()
            val problems = SpoilerScan.check(source, listOf(season), mapOf(TITLE to bytes), release = true)
            assertTrue(
                problems.any {
                    it.code == ProblemCode.PACK_PRIVATE_TEXT && it.ref == branch.ref &&
                        TITLE in it.message
                },
            )
            assertTrue(problems.none { branch.description in it.message })
        }
    }

    private fun mockAsset(
        id: String,
        kind: String,
    ) = AssetFile(id, kind, EMPTY, digest(id.encodeToByteArray()), AssetFacts())

    private companion object {
        const val TITLE = "title.pack"
        const val MINIMUM = 24
        const val PACKS = 7
        const val EMPTY = 0L
    }
}
