package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparisonItem
import studio.surfaces.cross.identified

internal class EvidenceRowsTest {
    @Test
    fun duplicateVisibleLabelsDoNotAliasRowsOrPutMessageTextInSavedKeys() {
        val thread = ThreadId("a")
        val file = AssetId("sheet")
        val message = Target.Message(thread, LABEL)
        val options = listOf(message, Target.Line(file, FIRST), LogRowTarget(file, FIRST), message)
        val keys = options.map { it to LABEL }.identified().map { it.key }
        val extra = Target.Message(ThreadId("b"), LABEL)
        val changed = (listOf(extra) + options).map { it to LABEL }.identified().drop(FIRST)
        assertEquals(keys, changed.map { it.key })
        assertEquals(options.size, keys.distinct().size)
        assertFalse(keys.any { LABEL in it })
    }

    @Test
    fun sameNamedPinAndFileAreDifferentItems() {
        val pin = ComparisonItem(Target.Pin(PinId("P01")), "pin", LABEL, "")
        val file = ComparisonItem(Target.File(AssetId("P01")), "file", LABEL, "")
        assertEquals(pin.label().title, file.label().title)
        assertFalse(pin.label().id == file.label().id)
    }

    private companion object {
        const val FIRST = 1
        const val LABEL = "shared words"
    }
}
