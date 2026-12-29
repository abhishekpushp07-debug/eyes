package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.surfaces.card.DecisionPrompt
import studio.surfaces.card.DecisionRow
import studio.surfaces.card.DecisionSheet
import studio.surfaces.scene.SceneHotspots
import studio.ui.phone.scene.ScenesA11y
import studio.ui.phone.scene.ScenesA11y.Button

internal class ScenePointListTest {
    @Test fun aConfirmedRowClosesTheRealSheetWithoutTestingAPoint() {
        val image = AssetId("art")
        val submitted = mutableListOf<Int>()
        val options = listOf(DecisionRow(2, "Left"), DecisionRow(0, "Right"), DecisionRow(1, "Middle"))
        val surface = SceneHotspots(
            DecisionSheet(DecisionPrompt(null, "Question"), options), image, image, true, false, true,
            mapOf("l" to 2, "r" to 0, "m" to 1), hit = { _, _ -> error("pointer") }, sendRow = submitted::add,
            submit = { error("ring") }, miss = { error("miss") },
        )
        surface.expand()
        val sheet = assertNotNull(surface.options)
        val actions = options.map { row ->
            Button(row.text) {
                sheet.tap(row.id)
                !sheet.asking
            }
        }
        val list = ScenesA11y.PointList("Points", actions, Button("Elsewhere") { error("miss") }, "Confirm")
        assertTrue(list.entries[1].press())
        assertTrue(sheet.asking)
        assertTrue(submitted.isEmpty())
        assertTrue(assertNotNull(list.confirmation).press())
        assertEquals(listOf(0), submitted)
    }
}
