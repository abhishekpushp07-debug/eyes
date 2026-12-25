package studio.engine

import kotlinx.serialization.json.Json
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.RevealLoop
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
    private val ops = listOf(Op.Enter(chat), message, Op.Lock("Break", false), message, Op.Lock("Final", true))

    @Test
    fun onlyTheCompactedSaveReopensAtTheEnding() {
        val pack = EpisodePack(sample.second.header, ops + Op.Lock("Other", false)).withHashes()
        val store = AtomicStore(MemoryFileSpace())
        SaveRig(store, source = SamplePacks { _, _ -> title to pack }).use { rig ->
            val first = rig.open()
            first.intent(Intent.Unlock())
            first.intent(Intent.Focus(chat))
            rig.time.advanceUntilIdle()
            assertEquals("Break", first.state.value.director.lockText)
            rig.close(first)

            val middle = rig.open()
            assertEquals(SessionStatus.PLAYING, middle.state.value.status)
            assertEquals("Break", middle.state.value.director.lockText)
            assertNull(middle.state.value.director.ending)
            middle.intent(Intent.Unlock())
            middle.intent(Intent.Focus(chat))
            rig.time.advanceUntilIdle()
            assertEquals(
                "Final",
                middle.state.value.director.ending
                    ?.text,
            )
            rig.close(middle)
            assertNull(assertNotNull(store.load().getOrNull()).current)

            val finished = rig.open()
            val state = finished.state.value
            assertEquals(SessionStatus.EPISODE_ENDED, state.status)
            assertTrue(state.director.locked)
            assertEquals("Final", state.director.lockText)
            assertEquals("Final", state.director.ending?.text)
            rig.close(finished)
        }
    }

    @Test
    fun reopeningEitherOfTwoConsecutiveLocksKeepsTheirOrder() {
        val labels = listOf("First break", "Second break")
        val locks = labels.map { Op.Lock(it, false) }
        val ops = listOf(Op.Enter(chat), message) + locks + listOf(message, Op.Lock("Final", true))
        val pack = EpisodePack(sample.second.header, ops).withHashes()
        val store = AtomicStore(MemoryFileSpace())
        SaveRig(store, source = SamplePacks { _, _ -> title to pack }).use { rig ->
            var session = rig.open()
            for (label in labels) {
                session.intent(Intent.Unlock())
                session.intent(Intent.Focus(chat))
                rig.time.advanceUntilIdle()
                assertEquals(label, session.state.value.director.lockText)
                rig.close(session)

                session = rig.open()
                val frame = session.state.value
                assertEquals(SessionStatus.PLAYING, frame.status)
                assertTrue(frame.director.locked)
                assertEquals(FIRST, frame.director.revealed)
                assertEquals(label, frame.director.lockText)
            }
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            rig.time.advanceUntilIdle()
            assertEquals(SECOND, session.state.value.director.revealed)
            assertEquals("Final", session.state.value.director.ending?.text)
            rig.close(session)
        }
    }

    @Test
    fun restoringAnIntermediateLockNeverSwallowsTheCliffhanger() {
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
                assertWaitingForUnlock(time.director)
                point
            }
        val onDisk = Json.encodeToString(DirectorSnapshot.serializer(), saved)
        val restored = Json.decodeFromString(DirectorSnapshot.serializer(), onDisk)
        assertEquals("", restored.lockText)
        start(pack, restored).use { time ->
            time.advanceUntilIdle()
            assertEquals(saved.revealed, time.director.state.value.revealed)
            assertEquals("Break", time.director.state.value.lockText)
            assertWaitingForUnlock(time.director)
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

    private fun assertWaitingForUnlock(loop: RevealLoop) {
        val state = loop.state.value
        assertTrue(state.locked)
        assertEquals(DirectorMode.IDLE, state.mode)
        assertTrue(state.notices.isEmpty())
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
