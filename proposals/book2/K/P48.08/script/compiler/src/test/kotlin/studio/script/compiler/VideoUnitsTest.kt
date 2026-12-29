package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import studio.kernel.AssetId
import studio.script.compiler.delivery.ClipBytes
import studio.script.compiler.delivery.cutVideoUnits

class VideoUnitsTest {
    private val clip = ClipBytes(AssetId("a"), 10, 24)

    @Test fun requiredFilesAloneCarryTheSmallClip() {
        val cut = cutVideoUnits(2, "episode", listOf(clip))
        assertEquals("episode", cut.required.name)
        assertEquals(360, cut.required.shortSide)
        assertEquals(mapOf(clip.id to 10L), cut.required.files)
        val big = requireNotNull(cut.companion)
        assertEquals("video_2", big.name)
        assertEquals(540, big.shortSide)
        assertEquals(mapOf(clip.id to 24L), big.files)
    }

    @Test fun oneOptionalUnitForAllClipsAndNoneForAnEmptyEpisode() {
        val pair = cutVideoUnits(1, "install", listOf(clip, clip.copy(id = AssetId("b"))))
        assertEquals(2, pair.required.files.size)
        assertEquals(pair.required.files.keys, pair.companion?.files?.keys)
        assertNull(cutVideoUnits(1, "install", emptyList()).companion)
        assertFailsWith<IllegalArgumentException> { cutVideoUnits(1, "install", listOf(clip, clip)) }
        assertFailsWith<IllegalArgumentException> { cutVideoUnits(2, "video_2", listOf(clip)) }
    }
}
