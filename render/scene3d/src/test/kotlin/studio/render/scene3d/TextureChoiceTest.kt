package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.render.scene3d.filament.TextureCaps
import studio.render.scene3d.filament.TextureChoice
import studio.render.scene3d.filament.TextureFormat
import studio.render.scene3d.filament.TextureSpec

internal class TextureChoiceTest {
    private val all = TextureCaps(astc = true, etc2 = true, maxAnisotropy = DRIVER_MAX)
    private val etc = all.copy(astc = false)
    private val none = etc.copy(etc2 = false)
    private val full = TextureSpec(FULL, FULL, LEVELS, alpha = false)

    @Test
    fun totalUsesWholeBlocksForTinyMipLevels() {
        val astc = requireNotNull(TextureChoice.plan(all, true, listOf(full)))
        val rgb = requireNotNull(TextureChoice.plan(etc, false, listOf(full)))
        val rgba = requireNotNull(TextureChoice.plan(etc, false, listOf(full.copy(alpha = true))))
        assertEquals(TextureFormat.ASTC_4X4, astc.formats.single())
        assertEquals(TextureFormat.ETC2_RGB, rgb.formats.single())
        assertEquals(TextureFormat.ETC2_RGBA, rgba.formats.single())
        assertEquals(RGBA_MIPS, astc.bytes)
        assertEquals(RGB_MIPS, rgb.bytes)
        assertEquals(astc.bytes, rgba.bytes)
        assertEquals(REFERENCE_MAX, astc.anisotropy)
        assertEquals(FILTERING_OFF, rgb.anisotropy)
    }

    @Test
    fun noCompressedFormatRequiresSmallTexture() {
        val small = TextureSpec(RAW_LIMIT, SHORT_EDGE, BASE_ONLY, alpha = true)
        val raw = requireNotNull(TextureChoice.plan(none, false, listOf(small)))
        assertEquals(TextureFormat.RGBA8, raw.formats.single())
        assertEquals(RAW_LIMIT * SHORT_EDGE * TEXEL_BYTES, raw.bytes)
        assertNull(TextureChoice.plan(none, false, listOf(small.copy(width = RAW_LIMIT.inc()))))
    }

    @Test
    fun providerBudgetUsesActualTransferAndGpuSupport() {
        val linear = full.copy(providerFormat = all.providerFormat(srgb = false))
        assertNull(TextureChoice.plan(all, true, listOf(linear)))
        val small = linear.copy(width = RAW_LIMIT, height = SHORT_EDGE, levels = BASE_ONLY)
        val raw = requireNotNull(TextureChoice.plan(all, true, listOf(small)))
        assertEquals(RAW_LIMIT * SHORT_EDGE * TEXEL_BYTES, raw.bytes)

        val bc3 = all.copy(bc3Linear = true, bc3Srgb = true)
        assertEquals(TextureFormat.ETC2_RGBA, bc3.providerFormat(srgb = true))
        assertEquals(TextureFormat.BC3, bc3.copy(etc2 = false).providerFormat(srgb = true))
        val supported = full.copy(providerFormat = bc3.providerFormat(srgb = false))
        val compressed = requireNotNull(TextureChoice.plan(bc3, true, listOf(supported)))
        assertEquals(TextureFormat.BC3, compressed.formats.single())
        assertEquals(RGBA_MIPS, compressed.bytes)
    }

    @Test
    fun oversizeAndInvalidMetadataRefusedBeforeUpload() {
        assertNull(TextureChoice.plan(all, true, List(OVER_BUDGET) { full }))
        assertNull(TextureChoice.plan(all, true, listOf(full.copy(levels = LEVELS.inc()))))
        assertNull(TextureChoice.plan(all, true, listOf(full.copy(width = Int.MAX_VALUE))))
        assertNull(TextureChoice.plan(all, true, listOf(full.copy(height = EMPTY))))
    }

    private companion object {
        const val FULL = 1024
        const val LEVELS = 11
        const val BASE_ONLY = 1
        const val EMPTY = 0
        const val RGBA_MIPS = 1_398_128L
        const val RGB_MIPS = 699_064L
        const val OVER_BUDGET = 35
        const val DRIVER_MAX = 16
        const val REFERENCE_MAX = 4
        const val FILTERING_OFF = 1
        const val RAW_LIMIT = 256
        const val SHORT_EDGE = 27
        const val TEXEL_BYTES = 4L
    }
}
