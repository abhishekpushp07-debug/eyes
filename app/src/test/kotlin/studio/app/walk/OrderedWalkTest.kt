package studio.app.walk

import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

/** The walk that somebody asked for by name: any title of this repository, one evening or all of them, road by road. */
@RunWith(ParameterizedRobolectricTestRunner::class)
internal class OrderedWalkTest(
    private val walk: WalkOrder.Walk?,
) : WalkCase() {
    @Test fun `as ordered`() {
        assumeNotNull(walk)
        stage { stage ->
            val finding = StopFinding(stage.player, stage.finger, stage.words)
            stage.play(checkNotNull(walk).plans(stage.title), atStop = listOf(WalkSave(stage.player), finding))
            finding.found().forEach { System.out.appendLine("finding=$it") }
        }
    }

    internal companion object {
        // Without an order there is one empty walk, because a test class must have a test.
        @JvmStatic
        @Parameters(name = "{0}")
        fun walks(): List<WalkOrder.Walk?> = WalkOrder.given?.walks() ?: listOf(null)
    }
}
