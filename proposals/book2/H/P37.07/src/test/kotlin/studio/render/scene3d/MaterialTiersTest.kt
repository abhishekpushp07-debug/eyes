package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.MaterialTiers.Finish.*
import studio.render.scene3d.filament.MaterialTiers.Issue
import studio.render.scene3d.filament.MaterialTiers.Kind
import studio.render.scene3d.filament.MaterialTiers.Sheet
import studio.render.scene3d.filament.MaterialTiers.Tier
import studio.render.scene3d.filament.MaterialTiers.finish
import studio.render.scene3d.filament.MaterialTiers.inspect

class MaterialTiersTest {
    @Test fun glassPaperAndThreadOnEachTier() {
        fun row(tier: Tier, samples: Int) = Kind.entries.map { finish(tier, it, true, samples) }
        assertEquals(listOf(REFRACTION, TWO_SIDED_TEXTURES, ALPHA_TO_COVERAGE), row(Tier.REFERENCE, 4))
        assertEquals(listOf(BLEND_HIGHLIGHT, TWO_SIDED_TEXTURES, MASK), row(Tier.MID, 1))
        assertEquals(listOf(STILLS, STILLS, STILLS), row(Tier.FLOOR, 4))
    }

    @Test fun threadRespectsGovernorAndTierCeilings() {
        assertEquals(MASK, finish(Tier.REFERENCE, Kind.THREAD, true, 1))
        assertEquals(MASK, finish(Tier.MID, Kind.THREAD, true, 4))
    }

    @Test fun disabledOrUnavailableKeepsEveryMaterialOnStills() {
        for (tier in Tier.entries) for (kind in Kind.entries) {
            assertEquals(STILLS, finish(tier, kind, false, 4))
            assertEquals(STILLS, finish(tier, kind, true, 0))
        }
    }

    @Test fun bookOnePackingAndDistinctPaperImagesPass() {
        val packing = setOf("KHR_texture_basisu", "KHR_mesh_quantization", "EXT_meshopt_compression")
        assertTrue(inspect(packing, packing, setOf("KHR_texture_basisu"), listOf(Sheet(0, 1))).isEmpty())
    }

    @Test fun optionalRequiredAndOverriddenExtensionsAreAllCheckedOnce() {
        val glass = "KHR_materials_transmission"
        val variant = "KHR_materials_variants"
        val issues = inspect(setOf(variant, glass), setOf(variant), setOf("X_unknown"), emptyList())
        assertEquals(listOf(glass, variant, "X_unknown").map { Issue("ASSET_MODEL_EXTENSION", it) }, issues)
        assertEquals(issues.take(1), inspect(emptySet(), setOf(glass), emptySet(), emptyList()))
    }

    @Test fun eachSheetNeedsItsOwnResolvedBackImage() {
        val sheets = listOf(Sheet(1, 0), Sheet(0, null), Sheet(1, -1), Sheet(2, 2), Sheet(null, 2))
        val issues = inspect(emptySet(), emptySet(), emptySet(), sheets)
        assertEquals((1..3).map { Issue("ASSET_MODEL_BACK_TEXTURE", sheet = it) } +
            Issue("ASSET_MODEL_FRONT_TEXTURE", sheet = 4), issues)
    }
}
