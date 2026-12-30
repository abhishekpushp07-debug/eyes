package studio.app.walk

import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import studio.testkit.Fixtures
import java.io.File

/** The walk that somebody asked for by name: any title of this repository, one evening or all of them, road by road. */
@RunWith(ParameterizedRobolectricTestRunner::class)
internal class OrderedWalkTest(
    private val walk: WalkOrder.Walk?,
) : WalkCase() {
    @Test fun `as ordered`() {
        assumeNotNull(walk)
        val home = File(PICTURES)
        val name = checkNotNull(walk).toString()
        stage(camera = WalkCamera(File(home, WalkFacts.folder(name)))) { stage ->
            val plans = walk.plans(stage.title)
            val finding = StopFinding(stage.player, stage.finger, stage.words)
            val facts = WalkFacts(name, plans) { stage.player.state }
            try {
                stage.play(plans, atStop = listOf(WalkSave(stage.player), finding, facts))
            } finally {
                facts.found = finding.found()
                facts.found.forEach { System.out.appendLine("finding=$it") }
                walked += facts
                WalkPage(checkNotNull(WalkOrder.given).title.value, walked, home).write(Fixtures.read(WalkPage.SHEET))
            }
        }
    }

    internal companion object {
        /** The walks of this order so far. The page is written anew after each, so that a build that dies leaves one. */
        private val walked = mutableListOf<WalkFacts>()

        // Without an order there is one empty walk, because a test class must have a test.
        @JvmStatic
        @Parameters(name = "{0}")
        fun walks(): List<WalkOrder.Walk?> = WalkOrder.given?.walks() ?: listOf(null)
    }
}
