package studio.script.compiler

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Placeholders
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class PlaceholdersTest {
    @Test fun partialArtIsPlayableOnlyInDevelopment() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val all = checkSeason(source, source.manifest.seasons.single())
        val season = all.copy(episodes = all.episodes.take(ONE))
        val assets = AssetManifest.collect(source)
        val pack = assertNotNull(Placeholders.resolve(source, season, assets).getOrNull()).single()
        assertFalse(pack.header.release)
        val refs = pack.header.assetRefs
        assertEquals(IMAGES, refs.count { it.placeholder && it.kind == "image" })
        assertEquals(ONE, refs.count { it.placeholder && it.kind == "voice" })
        val silent = refs.filter { it.kind == "image" && it.brief.isNullOrBlank() }
        assertTrue(silent.isEmpty(), "A photo has no description: $silent")
        val failure = assertIs<Outcome.Err>(Placeholders.resolve(source, season, assets, release = true))
        assertEquals(IMAGES + ONE, failure.problems.size)
        assertTrue(failure.problems.all { it.code == ProblemCode.ASSET_MISSING && it.ref != null })
    }

    private companion object {
        const val ONE = 1
        const val IMAGES = 6
    }
}
