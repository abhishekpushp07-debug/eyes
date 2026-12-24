package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparisonItem
import studio.surfaces.compare.ComparisonSelection

internal class PickInventoryTest {
    private val pin = ComparisonItem(Target.Pin(PinId("P01")), "pin", "Receipt", "")
    private val paper = ComparisonItem(Target.File(AssetId("sheet")), "document", "Ledger", "")
    private val image = ComparisonItem(Target.File(AssetId("frame")), "image", "Gate", "")

    @Test
    fun pickingFiltersByTypeAndNeverReusesTheReference() {
        val list = listOf(pin, paper, image)
        val docs = ComparisonSelection(list, "pin(P01)", setOf("document"))
        assertEquals(pin, docs.left)
        assertEquals(listOf(paper), docs.picker.candidates)
        assertFalse(docs.picker.pick(image))
        val any = ComparisonSelection(list, "file(sheet)", setOf("file", "pin"))
        assertEquals(paper, any.left)
        assertEquals(listOf(pin, image), any.picker.candidates)
        assertTrue(any.picker.pick(pin))
        assertTrue(any.picker.pick(image))
        assertTrue(any.picker.confirm(checkNotNull(any.picker.selected)) { assertEquals(image.target, it.target) })
    }

    @Test
    fun missingReferenceDoesNotManufactureAPreview() {
        val missing = ComparisonSelection(listOf(pin), "file(hidden)", setOf("file"))
        assertNull(missing.left)
        assertTrue(missing.picker.candidates.isEmpty())
    }
}
