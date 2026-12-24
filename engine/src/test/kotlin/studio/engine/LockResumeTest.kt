package studio.engine

import kotlinx.serialization.json.Json
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.RevealLoop
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class LockResumeTest {
    private val sample = sample()
    private val title = sample.first
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val message = Op.Sys(SysEvent("message"))

    @Test
    fun restoringAnIntermediateLockNeverSwallowsTheCliffhanger() {
        val ops = listOf(Op.Enter(chat), message, Op.Lock("Break", false), message, Op.Lock("Final", true))
        val pack = EpisodePack(sample.second.header, ops)
        val saved =
            start(pack).use { time ->
                time.director.unlock()
                time.director.focus(chat)
                time.advanceUntilIdle()
                val point = time.director.snapshot()
                assertEquals(FIRST, point.revealed)
                assertEquals("Break", point.lockText)
                assertNull(point.ending)
                assertEquals(DirectorMode.IDLE, time.director.state.value.mode)
                assertTrue(
                    time.director.state.value.notices
                        .isEmpty(),
                )
                point
            }
        val onDisk = Json.encodeToString(DirectorSnapshot.serializer(), saved)
        val restored = Json.decodeFromString(DirectorSnapshot.serializer(), onDisk)
        assertEquals("", restored.lockText)
        start(pack, restored).use { time ->
            time.advanceUntilIdle()
            assertEquals(saved.revealed, time.director.state.value.revealed)
            assertEquals("Break", time.director.state.value.lockText)
            assertEquals(DirectorMode.IDLE, time.director.state.value.mode)
            assertTrue(
                time.director.state.value.notices
                    .isEmpty(),
            )
            time.director.unlock()
            time.director.focus(chat)
            time.advanceUntilIdle()
            val end = time.director.state.value
            assertTrue(end.locked)
            assertEquals(DirectorMode.ENDED, end.mode)
            assertEquals(SECOND, end.revealed)
            assertEquals("Final", end.lockText)
            assertEquals("Final", end.ending?.text)
        }
    }

    private fun start(
        pack: EpisodePack,
        saved: DirectorSnapshot? = null,
    ) = VirtualDirector(
        { scope, clock -> RevealLoop(scope, title, pack, clock, restored = saved) },
        { it.state },
    ).also { it.director.onStep(CheckedVm.run(pack, World.start(title, pack))) }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
    }
}
