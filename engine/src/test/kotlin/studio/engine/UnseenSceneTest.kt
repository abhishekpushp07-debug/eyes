package studio.engine

import studio.engine.director.Recap
import studio.engine.director.SceneStarts
import studio.engine.session.Intent
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A scene has no page to scroll back to. Whoever does not see a beat has lost it, so it waits for his eyes. */
internal class UnseenSceneTest {
    private val beats = listOf("Rain.", "Somebody waits under the lamp.", "He has your coat on.")
    private val lines = List(3) { Op.Say(ClockStory.friend, Body.Text("Look out of the window.")) }
    private val chat = listOf(Op.Enter(ClockStory.chat)) + lines
    private val inScene = listOf(Op.Enter(OpContext.InScene))
    private val after = listOf(Op.Enter(ClockStory.chat), ClockStory.line("Did you see him?"), ClockStory.ask)
    private val rows = ClockStory.pack(chat + inScene + beats.map { Op.Narrate(listOf(it)) } + after)

    /** The same words in one row, whose beats come one after the other. */
    private val row = ClockStory.pack(chat + inScene + Op.Narrate(beats) + after)

    private var perRow = 1

    private fun both(play: (EpisodePack) -> Unit) {
        play(rows)
        perRow = beats.size
        play(row)
    }

    private fun ClockedSession.until(there: () -> Boolean) {
        repeat(A_MINUTE) { if (!there()) advance(TICK) }
        check(there()) { "Never came: $screen" }
    }

    private fun ClockedSession.begin() = now(Intent.Unlock(), Intent.Focus(ClockStory.chat))

    /** How many beats of the scene stand on the screen, and since when. */
    private fun ClockedSession.shown(): List<Pair<Int, Long>> {
        val frames = timeline().filter { it.state.director.scene != null }
        return frames
            .map { frame -> frame.state.director.run { beatsOf(revealed, assertNotNull(scene)) } to frame.atMs }
            .filter { it.first > 0 }
            .distinctBy { it.first }
    }

    private fun beatsOf(
        revealed: Int,
        scene: SceneStarts,
    ) = (revealed - lines.size) * perRow + scene.partialBeats.size

    private fun ClockedSession.gaps() = shown().zipWithNext { (_, before), (_, next) -> next - before }

    private fun undisturbed(pack: EpisodePack) =
        ClockStory.session(pack).use { v ->
            v.begin()
            v.advance(TEN_MINUTES)
            assertEquals(beats.indices.map { it + 1 }, v.shown().map { it.first })
            assertNull(v.screen.scene, "Without a page it goes by itself")
            v.gaps()
        }

    @Test
    fun noBeatBeginsBehindAPageAndTheLinesBeforeItGoOn() {
        both { pack ->
            val usual = undisturbed(pack)
            ClockStory.session(pack).use { v ->
                v.begin()
                v.until { v.screen.revealed == 1 }
                v.now(Intent.Covered(true))
                v.advance(TEN_MINUTES)
                assertEquals(lines.size, v.screen.revealed, "The lines of a chat stay, so they may come")
                assertEquals(emptyList(), v.shown())
                v.now(Intent.Covered(false))
                v.until { v.shown().isNotEmpty() }
                v.advance(TEN_MINUTES)
                assertEquals(usual, v.gaps(), "He has the time for each beat that he always has")
            }
        }
    }

    /** He opens the page in the middle of a beat. It has kept for him what was left of it. */
    @Test
    fun theBeatThatStandsKeepsStandingWithTheRestOfItsTime() {
        both { pack ->
            val usual = undisturbed(pack)
            ClockStory.session(pack).use { v ->
                v.begin()
                v.until { v.shown().size == 1 }
                v.advance(A_WHILE)
                v.now(Intent.Covered(true))
                v.advance(TEN_MINUTES)
                assertEquals(1, v.shown().size)
                v.now(Intent.Covered(false))
                v.until { v.shown().size == beats.size }
                assertEquals(usual.first() + TEN_MINUTES to usual.last(), v.gaps().run { first() to last() })
            }
        }
    }

    /** Seven hours, and the app was never ended. The page about last evening lies over the scene where he stopped. */
    @Test
    fun aSceneWaitsBehindTheRecap() {
        both { pack ->
            ClockStory.session(pack).use { v ->
                v.begin()
                v.until { v.shown().size == 1 }
                v.now(Intent.Pause)
                v.advance(Recap.RETURN_AFTER_MS + TICK)
                v.now(Intent.Resume)
                v.advance(A_MINUTE.toLong())
                assertEquals(true, v.screen.recap?.page)
                assertEquals(1, v.shown().size)
                v.now(Intent.DismissRecap(v.director.state.value.playback))
                assertEquals(1, v.shown().size, "What he left has to stand there when he comes back to it")
                v.until { v.shown().size == beats.size }
            }
        }
    }

    /** The page comes and goes at every moment of the evening, and the evening is the same one. */
    @Test
    fun noPageLosesABeatOrStopsTheStory() {
        both { pack ->
            val usual = undisturbed(pack)
            for (step in 1..STEPS) {
                ClockStory.session(pack).use { v ->
                    v.begin()
                    v.advance(step * STRIDE)
                    v.now(Intent.Covered(true))
                    v.advance(A_MINUTE.toLong())
                    v.now(Intent.Covered(false))
                    v.advance(TEN_MINUTES)
                    assertEquals(beats.size, v.shown().size, "at ${step * STRIDE}")
                    val kept = v.gaps().zip(usual).all { (gap, whole) -> gap >= whole }
                    assertEquals(true, kept, "${v.gaps()} at ${step * STRIDE}")
                    assertNull(v.screen.scene)
                }
            }
        }
    }

    private companion object {
        const val TICK = 1L
        const val A_WHILE = 100L
        const val A_MINUTE = 60_000
        const val TEN_MINUTES = 600_000L
        const val STEPS = 40
        const val STRIDE = 370L
    }
}
