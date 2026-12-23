package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.EpisodeEnding
import studio.engine.director.RevealLoop
import studio.engine.director.lockState
import studio.engine.director.minimumLockMs
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.testkit.EngineDriver
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class LockStateTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val pack = fixture.second

    @Test
    fun episodeStartsAtTheFirstForwardAndEndsAfterTheLastLock() {
        val player = EngineDriver.forTitle(referenceId)
        val start = player.start(EPISODE)
        val initial = start.emits.filterIsInstance<Emit.ItemAdded>().first()
        assertTrue((initial.item as Item.Bubble).meta.forwarded)
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock) }, { it.state }).use { time ->
            val loop = time.director
            loop.onStep(start)
            time.advanceUntilIdle()
            val locked = loop.state.value
            assertTrue(locked.locked)
            assertNull(locked.focus)
            assertEquals(NONE, locked.revealed)
            assertEquals(initial.context, locked.notices.single().context)
            loop.unlock(locked.notices.single())
            finish(time, player)
            val expected =
                player.step.emits
                    .filterIsInstance<Emit.Locked>()
                    .last()
            val ending = time.timeline().first { it.state.ending != null }
            val ended = time.timeline().first { it.state.mode == DirectorMode.ENDED }
            assertEquals(EpisodeEnding(expected.text), ended.state.ending)
            assertEquals(player.world.seq, ended.state.revealed)
            assertTrue(ended.state.locked)
            assertTrue(ended.atMs - ending.atMs >= title.manifest.pacing.minimumLockMs)
        }
    }

    @Test
    fun aMidStoryLockDoesNotEndTheEpisode() {
        val pause = Emit.Locked("Pause", false).lockState()
        assertTrue(pause.locked)
        assertEquals("Pause", pause.text)
        assertNull(pause.ending)
    }

    private fun finish(
        time: VirtualDirector<RevealLoop, studio.engine.director.DirectorState>,
        player: StoryDriver,
    ) {
        val loop = time.director
        repeat(INPUT_LIMIT) {
            time.advanceUntilIdle()
            val state = loop.state.value
            when {
                state.mode == DirectorMode.ENDED -> {
                    return
                }

                state.locked -> {
                    loop.unlock(state.notices.lastOrNull())
                }

                state.mode == DirectorMode.WAITING_FOCUS -> {
                    loop.focus(state.notices.last().context)
                }

                else -> {
                    val input = checkNotNull(FirstRight(player.fixture, player.step))
                    if (input == Input.Send) assertFalse(state.ready == null)
                    loop.onStep(player.apply(input))
                }
            }
        }
        error("The director never reached the ending lock")
    }

    private companion object {
        const val EPISODE = 1
        const val NONE = 0
    }
}
