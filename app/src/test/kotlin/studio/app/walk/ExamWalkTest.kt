package studio.app.walk

import kotlinx.collections.immutable.toPersistentList
import org.robolectric.annotation.Config
import studio.engine.phone.examination
import studio.engine.vm.Input
import studio.kernel.TitleId
import studio.script.model.ir.Target
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import kotlin.test.Test
import kotlin.test.assertEquals

/** P58.24: through somebody else's phone with the finger, with a screen reader in large writing, and until the time is over. */
@Config(application = ExamWalkTest.App::class)
internal class ExamWalkTest : WalkCase() {
    @Test fun `with the finger he has his whole time when the phone opens`() = stage { it.first(Road.Best) }

    @Test fun `with a screen reader and large writing`() =
        stage(HeldPhone("by names, large", large = true, spoken = true)) { it.first(Road.Best) }

    /** He opens the phone, looks at one thing after another and answers nothing. */
    @Test fun `until the desk takes the phone back`() =
        stage { stage ->
            val known =
                stage.title
                    .evening(FIRST)
                    .beats
                    .map { it.input }
                    .take(UNTIL_OPEN)
            val road = Road.Given((known + Input.Timeout(UNTIL_OPEN)).toPersistentList())
            stage.first(road)
        }

    private fun WalkStage.first(road: Road) = play(listOf(title.evening(FIRST, road)), atStop = listOf(Purse(this)))

    /** The story never spends a minute of his. Whatever was opened, he has opened himself. */
    private class Purse(
        private val stage: WalkStage,
    ) : AtStop {
        override fun stop(
            plan: WalkPlan,
            answer: Int,
        ) {
            if (answer != UNTIL_OPEN) return
            val session = stage.player.session
            val visit = checkNotNull(session.examination(session.state.value, plan.title))
            assertEquals(visit.given, visit.left, "Opened before he could choose: ${visit.looks}")
            assertEquals(emptyList<Target>(), visit.looks.map { it.target })
        }
    }

    internal class App : WalkApp(TitleId("p58"))

    private companion object {
        const val FIRST = 1

        /** The answers before the phone lies open. */
        const val UNTIL_OPEN = 2
    }
}
