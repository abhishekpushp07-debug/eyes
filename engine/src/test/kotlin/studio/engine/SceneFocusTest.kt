package studio.engine

import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.world.Carry
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class SceneFocusTest {
    @Test
    fun aSceneWithoutAHeaderTakesTheScreenAndLeavesWhenAChatOpens() {
        val (title, base) = sample()
        val chat =
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            )
        val ops = listOf(Op.Narrate(listOf("Later")), Op.Enter(chat), Op.Ask(INDEX))
        val pack = EpisodePack(base.header, ops, base.interactions)
        (title to pack).sessionClock().use { time ->
            time.advanceUntilIdle()
            val screen = time.director.state.value.director
            assertFalse(screen.locked)
            assertEquals(OpContext.InScene, screen.focus)
            assertNotNull(screen.scene)
            assertEquals(FIRST, screen.revealed)
            time.perform(Intent.Focus(chat))
            assertNull(time.director.state.value.director.scene)
        }
    }

    @Test
    fun episodeFourAlwaysShowsItsFirstEventOnAnUnlockedScreen() {
        val driver = EngineDriver.forTitle(referenceId)
        for (episode in FIRST until FOURTH) {
            driver.start(episode)
            driver.runPolicy(FirstRight)
        }
        val carry = assertNotNull(driver.world.result).carry
        val episode = sample(referenceId, FOURTH)
        repeat(SEEDS) { seed ->
            episode.sessionClock(if (seed % ROUTES == INDEX) carry else Carry(), seed.toLong()).use { time ->
                time.perform(Intent.SetPace(Pace.NORMAL))
                time.followNotices()
                val first =
                    time
                        .timeline()
                        .first { it.state.director.revealed >= FIRST }
                        .state.director
                assertFalse(first.locked, "seed $seed")
                assertEquals(FIRST, first.revealed, "seed $seed")
            }
        }
    }

    private companion object {
        const val FIRST = 1
        const val FOURTH = 4
        const val SEEDS = 40
        const val INDEX = 0
        const val ROUTES = 2
    }
}
