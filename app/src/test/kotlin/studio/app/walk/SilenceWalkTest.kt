package studio.app.walk

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.robolectric.annotation.Config
import studio.engine.director.TimePolicy
import studio.engine.vm.Input
import studio.kernel.TitleId
import studio.script.model.ir.Nothing
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan

/**
 * Decision 141: three questions whose right answer is to say nothing, on the mounted phone. A search and an act have a button
 * for it, and the third has a clock that says it for him.
 */
@Config(application = SilenceWalkTest.App::class)
internal class SilenceWalkTest : WalkCase() {
    @Test fun `who says nothing is heard, and the clock says it for him in the end`() = stage { it.play(it.season()) }

    @Test fun `who gives something away first can still say nothing`() = stage { it.play(it.season(Road.WrongFirst)) }

    @Test fun `somebody who only hears the phone says nothing too`() =
        stage(HeldPhone("read aloud", spoken = true)) { it.play(it.season(Road.WrongFirst)) }

    @Config(qualifiers = "w360dp-h568dp-mdpi")
    @Test
    fun `on a small phone with letters twice as large`() =
        stage(HeldPhone("small, twice as large", letters = HeldPhone.TWICE)) { it.play(it.season(Road.WrongFirst)) }

    /** Whoever needs time has no clock that could say it for him. Then the third question has the button too. */
    @Test
    fun `without a clock the button says it for him`() {
        val title = TitleId("p63-quiet")
        val untimed =
            HeldPhone("without a clock", spoken = true) {
                it.copy(timePolicy = TimePolicy.Untimed, countdownsMet = setOf(title))
            }
        stage(untimed) { stage ->
            val first = stage.title.season().first()
            val silent = Road.Given(List(QUESTIONS) { Input.Submit(it, Nothing) }.toPersistentList())
            stage.play(listOf(WalkPlan.of(stage.title.pack, first.pack, silent)))
        }
    }

    internal class App : WalkApp(TitleId("p63-quiet"))
}

private const val QUESTIONS = 3
