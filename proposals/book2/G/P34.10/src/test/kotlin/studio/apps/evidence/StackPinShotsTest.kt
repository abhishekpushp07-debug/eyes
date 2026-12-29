package studio.apps.evidence

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.pin.StackPin

/** Presentation states only. The fanned image is a synthetic token. */
internal class StackPinShotsTest {
    @Test fun cardDetailAndExpandedPickerPreserveTheOriginalOrderAndCaption() {
        val stack = StackPin(stackBoard(), "a", "  X…\n")
        val card = stack.card()!!
        assertEquals("fan", card.image.fan)
        assertEquals(3, card.stackSize)
        assertEquals("  X…\n", stack.caption)
        val details = stack.details()!!
        assertEquals(listOf("C", "B", "A"), details.map { it.second })
        val picker = stack.Picker(true, true)
        picker.expanded = true
        assertEquals(details.map { it.first.target.file }, picker.files.map { it.file })
        assertEquals("a", picker.whole?.pin)
    }
}
