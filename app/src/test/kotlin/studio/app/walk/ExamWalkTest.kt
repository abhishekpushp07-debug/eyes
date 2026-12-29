package studio.app.walk

import org.robolectric.annotation.Config
import studio.engine.phone.examination
import studio.kernel.TitleId
import studio.sim.walk.WalkPlan
import kotlin.test.Test
import kotlin.test.assertEquals

/** P58.24: the player's walk through somebody else's phone, and what each minute of it was spent on. */
@Config(application = ExamWalkTest.App::class)
internal class ExamWalkTest : WalkCase() {
    @Test fun `with the finger`() =
        stage { stage ->
            stage.play(listOf(stage.title.evening(FIRST, studio.sim.walk.Road.Best)), atStop = listOf(Purse(stage)))
        }

    /** The story itself never spends a minute of his. */
    private class Purse(
        private val stage: WalkStage,
    ) : AtStop {
        override fun stop(
            plan: WalkPlan,
            answer: Int,
        ) {
            val session = stage.player.session
            val visit = session.examination(session.state.value, plan.title) ?: return
            System.out.appendLine("answer $answer: ${visit.left} left, ${visit.looks}")
        }
    }

    internal class App : WalkApp(TitleId("p58"))

    private companion object {
        const val FIRST = 1
    }
}
