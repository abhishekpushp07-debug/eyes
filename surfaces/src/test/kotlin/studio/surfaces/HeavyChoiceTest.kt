package studio.surfaces

import studio.surfaces.card.HeavyChoice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class HeavyChoiceTest {
    private val sent = mutableListOf<String>()

    @Test
    fun cancelAtHalfOrHoldToThresholdExactlyOnce() {
        val choice = HeavyChoice<String>(false)
        choice.begin("a", START)
        choice.tick("a", HALF, sent::add)
        assertEquals(HALF_FRACTION, choice.progress("a", HALF))
        choice.cancel()
        choice.tick("a", END, sent::add)
        assertTrue(sent.isEmpty())
        choice.begin("a", START)
        choice.tick("b", END, sent::add)
        choice.tick("a", END, sent::add)
        choice.tick("a", END, sent::add)
        assertEquals(listOf("a"), sent)
    }

    @Test
    fun accessibleConfirmationBindsToTheMostRecentSelection() {
        val choice = HeavyChoice<String>(true)
        choice.begin("a", START)
        choice.tick("a", END, sent::add)
        choice.select("a")
        choice.select("b")
        choice.confirm("a", sent::add)
        assertTrue(sent.isEmpty())
        choice.confirm("b", sent::add)
        choice.confirm("b", sent::add)
        assertEquals(listOf("b"), sent)
    }

    private companion object {
        const val START = 50L
        const val HALF = 350L
        const val END = 650L
        const val HALF_FRACTION = 0.5f
    }
}
