package studio.apps.evidence

import studio.apps.evidence.drop.DockBehaviour
import studio.apps.evidence.drop.DockSide
import studio.apps.evidence.drop.PhoneLayer
import studio.apps.evidence.drop.PinDrop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class DockBehaviourTest {
    @Test
    fun tucksOnlyOnVisibleLayersAndPulsesOnNewGrants() {
        for (layer in listOf(PhoneLayer.Lock, PhoneLayer.Scene)) {
            assertNull(DockBehaviour.visible(layer, DockSide.Right, false, false, COUNT))
        }
        for (layer in listOf(PhoneLayer.App, PhoneLayer.Home)) {
            val left = DockBehaviour(DockSide.Left, true, COUNT)
            assertEquals(left, DockBehaviour.visible(layer, DockSide.Left, true, false, COUNT))
            assertEquals(left, DockBehaviour.visible(layer, DockSide.Left, false, true, COUNT))
            assertEquals(left.copy(tucked = false), DockBehaviour.visible(layer, DockSide.Left, false, false, COUNT))
        }
        val dock = PinDrop(BEFORE, EMPTY)
        val pulses = mutableListOf<Int>()
        for (event in listOf(NOW, NOW, BEFORE)) dock.accept(event, COUNT, null) { pulses += dock.count }
        assertEquals(listOf(COUNT), pulses)
    }

    private companion object {
        const val BEFORE = 0L
        const val NOW = 1L
        const val EMPTY = 0
        const val COUNT = 1
    }
}
