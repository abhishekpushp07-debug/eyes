package studio.app.walk

import org.junit.Test
import kotlin.test.assertEquals

internal class StopFindingTest : WalkCase() {
    @Test fun `every stop of the practice title is a screen that a player can use`() =
        stage {
            val finding = StopFinding(it.player)
            it.play(it.season(), atStop = listOf(finding))
            assertEquals(emptyList(), finding.found())
        }
}
