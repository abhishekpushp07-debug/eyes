package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolsTwoA11yTest {
    @Test
    fun describePlaceAndConfirmTheMountedRing() = spokenComparison()

    @Test
    fun attachMoveAndCommitBothItemsThroughSpokenControls() = spokenBoard()

    @Test
    fun writeEveryBlankAndSignThroughSpokenControls() = spokenLedger()

    @Test
    fun choosingAnImageDescriptionPlacesARingOnly() {
        val rings = mutableListOf<String?>()
        val frame = CompareDescriptions("x", "y", listOf("id" to "A"), "other") { rings.add(it) }
        assertEquals(listOf("A", "other"), frame.choices.map { it.label })
        frame.choices.first().activate()
        frame.choices.last().activate()
        assertEquals(listOf("id", null), rings)
    }

    @Test
    fun movingASlotUpdatesTheSpokenSubmission() {
        val order = mutableListOf("b", "a")
        var submitted = emptyList<String>()

        fun sequence() =
            SpokenSequence(
                labels = order,
                moveLabel = { from, to -> "$from → $to" },
                move = { from, to -> order.add(to, order.removeAt(from)) },
                commitLabel = { it.joinToString() },
                commit = { submitted = order.toList() },
            )
        sequence()
            .slots
            .first()
            .moves
            .single()
            .activate()
        val final = sequence().submit
        assertEquals("a, b", final.label)
        final.activate()
        assertEquals(listOf("a", "b"), submitted)
    }

    @Test
    fun radioSelectionAndPagePositionsUseTheShownOrder() {
        var current = "a"
        val claims = spokenClaims(listOf("a" to "X", "b" to "Y"), current) { current = it }
        assertTrue(claims.first().selected)
        assertFalse(claims.last().selected)
        claims.last().action.activate()
        assertEquals("b", current)
        val opened = mutableListOf<Int>()
        val blanks =
            spokenBlanks(listOf(null, "?"), { n, count, word -> "$n/$count ${word.orEmpty()}" }) {
                opened.add(it)
            }
        assertEquals("2/2 ?", blanks.last().label)
        blanks.forEach { it.activate() }
        assertEquals(blanks.indices.toList(), opened)
    }
}
