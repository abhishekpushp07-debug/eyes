package studio.engine

import kotlinx.serialization.json.Json
import studio.engine.director.DirectorSnapshot
import studio.engine.director.RevealLoop
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.PlaceId
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SceneRestoreTest {
    private val title = sample(referenceId).first
    private val source = sample(referenceId).second
    private val beats = listOf("Arrive", "Wait", "Leave")
    private val end =
        Op.Enter(
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            ),
        )
    private val header = Op.Scene(PlaceId("station"), beats)
    private val gap = title.manifest.pacing.bubbleGapMs

    /** The process dies while the first narration is being read. Through the save, as on a real phone. */
    @Test
    fun theLinesThatWereReadStandAgainAtOnceAndTheNextOneFollows() {
        val pack = EpisodePack(source.header, listOf(header, end, Op.Lock("Finish", true)))
        val step = CheckedVm.run(pack, World.start(title, pack))
        val point = whileReading(pack, step)
        assertEquals(beats.take(ONE), point.scene?.partialBeats?.toList())
        val saved = CanonicalJson.encode(DirectorSnapshot.serializer(), point).decodeToString()
        assertTrue(beats.none { it in saved })
        VirtualDirector(
            { scope, clock ->
                val restored = Json.decodeFromString(DirectorSnapshot.serializer(), saved)
                RevealLoop(scope, title, pack, clock, restored = restored)
            },
            { it.state },
        ).use { time ->
            val state = time.director.state
            time.director.onStep(step)
            time.advance(NOW)
            assertEquals(ONE, state.value.revealed)
            assertEquals(
                beats.take(ONE),
                state.value.scene
                    ?.partialBeats
                    ?.toList(),
            )
            time.advance(gap)
            assertEquals(ONE, state.value.revealed)
            assertEquals(
                beats.dropLast(ONE),
                state.value.scene
                    ?.partialBeats
                    ?.toList(),
            )
            time.advance(gap + title.manifest.pacing.ceilMs - ONE)
            assertEquals(ONE.inc(), state.value.revealed)
            assertNotNull(state.value.scene)
            time.advance(ONE.toLong())
            assertNull(state.value.scene)
        }
    }

    private fun whileReading(
        pack: EpisodePack,
        step: Step,
    ): DirectorSnapshot =
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) },
            { it.state },
        ).use { time ->
            time.director.onStep(step)
            time.advance(gap + gap)
            time.director.snapshot()
        }

    @Test
    fun aSaveWithoutAnUnfinishedNarrationKeepsItsShape() {
        val saved = CanonicalJson.encode(DirectorSnapshot.serializer(), DirectorSnapshot(ONE)).decodeToString()
        assertFalse("linesRead" in saved)
    }

    private companion object {
        const val NOW = 0L
        const val ONE = 1
    }
}
