package studio.surfaces

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.surfaces.card.DecisionPrompt
import studio.surfaces.card.DecisionRow
import studio.surfaces.card.DecisionSheet
import studio.surfaces.scene.SceneChoice
import studio.surfaces.scene.SceneChoice.Style

internal class SceneChoiceTest {
    private val prompt = DecisionPrompt.parse("Ask · Q", setOf("Ask"))
    private val rows = listOf(DecisionRow(7, "\"A\""), DecisionRow(0, " B "), DecisionRow(3, "“C”"))
    private val sheet = DecisionSheet(prompt, rows)
    private val sent = mutableListOf<Int>()
    private val scene = SceneChoice(sheet, false, false, sent::add)

    @Test fun promptPrecedesThreeUnchangedRowsAndEachUsesTheSheetHandle() {
        val order = mutableListOf<Any>()
        val speech = Style.UPRIGHT_SPEECH
        scene.draw(order::add, { row, style -> order.add(row to style) }, { error("Future") })
        assertEquals(listOf<Any>(prompt, rows[0] to speech, rows[1] to Style.ITALIC_ACTION, rows[2] to speech), order)
        for (row in rows) {
            val baseline = mutableListOf<Int>()
            DecisionSheet(prompt, rows).choose(row.id, baseline::add)
            val actual = mutableListOf<Int>()
            val bound = SceneChoice(DecisionSheet(prompt, rows), false, false, actual::add)
            bound.tap(-1)
            bound.tap(row.id)
            bound.tap(7)
            assertEquals(listOf(row.id), baseline)
            assertEquals(baseline, actual)
        }
    }

    @Test fun wrongPickPlaysInPlaceAndOnlyMatchingRetryReopens() {
        scene.tap(0)
        var beats = 0
        scene.draw({ error("Early prompt") }, { _, _ -> error("Early options") }, { beats++ })
        assertEquals(1, beats)
        assertFalse(scene.retry(setOf(3)))
        assertTrue(scene.retry(setOf(0)))
        assertFalse(sheet.rows[1].enabled)
        scene.tap(0)
        scene.tap(7)
        assertEquals(listOf(0, 7), sent)
    }

    @Test fun continuousHoldIsRequiredAndCannotMoveBetweenRows() {
        val heavy = SceneChoice(sheet, true, false, sent::add)
        heavy.tap(7)
        heavy.begin(7, 0)
        assertEquals(0.5f, heavy.progress(7, 300))
        heavy.cancel()
        heavy.tick(7, 600)
        heavy.begin(3, 700)
        heavy.tick(3, 1299)
        heavy.tick(7, 1300)
        assertTrue(sent.isEmpty())
        heavy.tick(3, 1300)
        heavy.tick(3, 1301)
        assertEquals(listOf(3), sent)
    }

    @Test fun accessibleConfirmationIsSeparateAndDisposalRetiresActions() {
        val accessible = SceneChoice(sheet, true, true, sent::add)
        accessible.tap(0)
        accessible.tap(0)
        accessible.confirm(3)
        assertEquals(0, accessible.confirmation)
        assertTrue(sent.isEmpty())
        accessible.confirm(0)
        assertTrue(accessible.retry(setOf(0)))
        accessible.tap(0)
        assertNull(accessible.confirmation)
        accessible.tap(7)
        accessible.dispose()
        accessible.confirm(7)
        accessible.tap(3)
        assertFalse(accessible.asking)
        assertEquals(listOf(0), sent)
    }
}
