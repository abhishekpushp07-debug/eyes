package studio.apps.evidence

import studio.apps.evidence.drop.ManualPin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ManualPinTest {
    @Test
    fun oneSoftGlintRequiresContinuousVisibilityAndPermission() {
        val offer = ManualPin("item", true)
        assertFalse(offer.glint(START, true))
        assertFalse(offer.glint(EIGHT_SECONDS, false))
        assertFalse(offer.glint(EIGHT_SECONDS, true))
        assertTrue(offer.glint(TWICE, true))
        assertFalse(offer.glint(TWICE, true))
        val silent = ManualPin("item", false)
        assertFalse(silent.glint(START, true))
        assertFalse(silent.glint(EIGHT_SECONDS, true))
    }

    @Test
    fun onlyALiveMatchingOfferUsesTheStoryPath() {
        val manual = mutableListOf<String>()
        val player = mutableListOf<String>()
        val offer = ManualPin("a", true)
        offer.save("b", manual::add, player::add)
        offer.save("a", manual::add, player::add)
        val expired = ManualPin("c", true)
        expired.expire()
        expired.save("c", manual::add, player::add)
        assertEquals(listOf("a"), manual)
        assertEquals(listOf("b", "c"), player)
    }

    private companion object {
        const val START = 0L
        const val EIGHT_SECONDS = 8_000L
        const val TWICE = 16_000L
    }
}
