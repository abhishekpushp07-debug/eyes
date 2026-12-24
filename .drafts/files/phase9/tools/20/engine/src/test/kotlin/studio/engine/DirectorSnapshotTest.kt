package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.director.restore
import studio.engine.director.snapshot
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class DirectorSnapshotTest {
    private val fixture = sample()
    private val title = fixture.first
    private val pack = fixture.second
    private val start = World.start(title, pack)

    @Test
    fun fiftyRestartsPreserveTheVisiblePrefixAndRemainingOrder() {
        val (duration, finalHash) =
            Walk().use { path ->
                path.play()
                path.time.nowMs.toInt() to WorldHash.of(path.step.world)
            }
        var rng = Rng(SEED)
        repeat(COUNT) {
            val (instant, next) = rng.nextInt(duration)
            rng = next
            Walk().use { path ->
                path.play(instant.toLong())
                val expected = path.visible()
                val revealed = path.state.revealed
                path.time.director.pause()
                path.time.advance(NOW)
                val point = path.time.director.snapshot()
                Walk(path.journal, point).use { restored ->
                    assertEquals(revealed, restored.state.revealed)
                    compareViews(expected, restored.visible(), path.step.world)
                    restored.play()
                    assertEquals(finalHash, WorldHash.of(restored.step.world))
                    val actual =
                        restored.time
                            .timeline()
                            .map { it.state.revealed }
                            .distinct()
                    assertEquals((revealed..restored.step.world.seq).toList(), actual)
                }
            }
        }
    }

    @Test
    fun gateAndFixedWaitSurviveWithoutCopyingTransitoryIndicators() {
        val gate = Gate(HOUR, "Schedule")
        val point = DirectorState(gate = gate).snapshot(elapsedHoldMs = ELAPSED)
        assertEquals(ELAPSED, point.elapsedHoldMs)
        assertEquals(gate, point.restore().gate)
        assertTrue(point.restore().typing.isEmpty())
    }

    private fun compareViews(
        expected: RevealedWorld,
        actual: RevealedWorld,
        world: World,
    ) {
        val contexts = world.threads.keys.map { OpContext.InThread(it) } + world.timelines.keys
        for (context in contexts) assertEquals(expected.items(context), actual.items(context))
        assertEquals(expected.interaction, actual.interaction)
        assertEquals(expected.storyClock, actual.storyClock)
        assertEquals(expected.offers, actual.offers)
        assertEquals(expected.ended, actual.ended)
    }

    private inner class Walk(
        var journal: Journal = Journal(),
        restored: DirectorSnapshot? = null,
    ) : AutoCloseable {
        var step = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal)).step
        val time =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, pack, clock, restored = restored) },
                { it.state },
            )
        val state get() = time.director.state.value

        init {
            time.director.onStep(step)
            time.advance(NOW)
        }

        fun visible() = RevealedWorld(step.world, state.revealed, pack)

        fun play(until: Long = Long.MAX_VALUE) {
            repeat(MAX_TICKS) {
                if (time.nowMs >= until || state.mode == DirectorMode.ENDED) return
                val loop = time.director
                when {
                    state.locked && state.ending == null -> loop.unlock(state.notices.lastOrNull())
                    state.mode == DirectorMode.WAITING_FOCUS -> loop.focus(state.notices.last().context)
                    state.mode == DirectorMode.IDLE || state.ready != null -> answer()
                }
                time.advance(minOf(TICK, until - time.nowMs))
            }
            error("No ending at ${step.world.cursor.pc} in ${state.mode}")
        }

        private fun answer() {
            val input = FirstRight(fixture, step) ?: return
            if (input == Input.Send && state.ready == null) return
            val before = step.world
            step = validStep(pack, before, input)
            journal = journal.append(input, before, step)
            time.director.onStep(step)
        }

        override fun close() = time.close()
    }

    private companion object {
        const val SEED = 9_020L
        const val COUNT = 50
        const val MAX_TICKS = 10_000
        const val TICK = 250L
        const val NOW = 0L
        const val HOUR = 3_600_000L
        const val ELAPSED = 740L
    }
}
