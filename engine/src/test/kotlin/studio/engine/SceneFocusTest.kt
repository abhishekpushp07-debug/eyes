package studio.engine

import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun aSceneCardWaitsForTheLastRowUntilItsReadingTimeOrATap() {
        val (title, base) = sample()
        val ops = listOf(Op.Narrate(listOf("Read this first")), Op.Ask(INDEX), Op.Lock("End", true))
        val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Pick", null, listOf(OptionDef("Ok")))
        val pack = EpisodePack(base.header, ops, listOf(question))
        val timing = title.manifest.pacing
        for (tap in listOf(false, true)) {
            (title to pack).sessionClock().use { time ->
                val session = time.director
                time.advance(timing.bubbleGapMs)
                assertEquals(FIRST, session.state.value.director.revealed)
                assertNotNull(session.state.value.director.scene)
                assertNull(session.state.value.decisionContext)
                if (tap) {
                    session.intent(Intent.Hurry)
                    time.advance(ZERO_MS)
                } else {
                    time.advance(timing.ceilMs.coerceAtLeast(MIN_SCENE_MS).dec())
                    assertNull(session.state.value.decisionContext)
                    time.advance(TICK_MS)
                }
                assertEquals(OpContext.InScene, session.state.value.decisionContext)
            }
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

    @Test
    fun everySceneInTheLastThreeEpisodesLeavesTimeForItsFinalRow() {
        val route = mutableListOf<Input>()
        val driver = EngineDriver.forTitle(referenceId) { _, input -> input?.let(route::add) }
        for (episode in FIRST until FOURTH) {
            driver.start(episode)
            driver.runPolicy(FirstRight)
        }
        var carry = assertNotNull(driver.world.result).carry
        for (episode in FOURTH..LAST) {
            route.clear()
            driver.start(episode)
            driver.runPolicy(FirstRight)
            driver.fixture.sessionClock(carry).use { time ->
                time.perform(Intent.SetPace(Pace.NORMAL))
                time.followNotices()
                for (input in route) {
                    time.perform(Intent.Play(input))
                    time.followNotices()
                }
                assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
                val expected =
                    driver.world.timelines[OpContext.InScene]
                        .orEmpty()
                        .map { it.seq }
                assertTrue(expected.isNotEmpty())
                assertEquals(expected, time.sceneRows(episode, driver.fixture.first.manifest.pacing.ceilMs))
                carry = assertNotNull(time.director.world.result).carry
            }
        }
    }

    private fun SessionClock.sceneRows(
        episode: Int,
        minimumMs: Long,
    ): List<Int> {
        val rows = mutableListOf<Int>()
        var start: Int? = null
        var lastRowMs = ZERO_MS
        for ((at, frame) in timeline()) {
            val screen = frame.director
            val header = screen.scene?.headerSeq
            if (start != null && start != header) {
                val duration = at - lastRowMs
                val visit = "E$episode scene $start through ${rows.last()}: ${duration}ms"
                assertTrue(duration >= minimumMs, visit)
                System.out.appendLine(visit)
            }
            start = header
            if (header != null && screen.revealed >= header && screen.revealed != rows.lastOrNull()) {
                assertFalse(screen.locked)
                val row = frame.view.items(OpContext.InScene).last()
                assertEquals(screen.revealed, row.seq)
                rows.add(row.seq)
                lastRowMs = at
            }
        }
        assertNull(start)
        return rows
    }

    private companion object {
        const val ZERO_MS = 0L
        const val TICK_MS = 1L
        const val MIN_SCENE_MS = 2_500L
        const val LAST = 6
        const val FIRST = 1
        const val FOURTH = 4
        const val SEEDS = 40
        const val INDEX = 0
        const val ROUTES = 2
    }
}
