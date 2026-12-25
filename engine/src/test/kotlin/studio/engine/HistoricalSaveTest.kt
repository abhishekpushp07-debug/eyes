package studio.engine

import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.session.ReplayCodes
import studio.engine.session.SessionNotice
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.evidenceId
import studio.kernel.Hash
import studio.kernel.SaveFormat
import studio.script.model.ir.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Actual primary files captured from practice sessions. Add new versions here, never rewrite older files. */
internal class HistoricalSaveTest {
    @Test
    fun everyPublishedFormatOpensInLateEpisodes() {
        // v1 c1f140d8 removed a carried bookmark in episode four. v2 ab95e62e with repair 40 removed it in episode one.
        val versions =
            listOf(
                listOf(
                    "2437138be6b393a3e0b35a91ab63925f1fbad58d3dffaf79a63511c70f8dec03",
                    "a4f876b00a616c8b246755ce878479860051ac9c1d453dcaac48ae23fc57df85",
                ),
                listOf(
                    "05cac235390c8a7967fe2dc22d947e063fd8fe72404caecf5ebdb73f0e0f66ce",
                    "c780f3a6e209bb31238bdebd6155f78a0836aa5b0de08c39ce2e07cdf6bfc4cb",
                ),
            )
        assertEquals(SaveFormat.CURRENT, versions.size)
        versions.forEachIndexed { index, digests ->
            resume(index.inc(), FOUR, REVEAL_FOUR, digests.first())
            resume(index.inc(), SIX, REVEAL_SIX, digests.last())
        }
    }

    private fun resume(
        version: Int,
        episode: Int,
        revealed: Int,
        digest: String,
    ) {
        val name = "/saves/v$version-e$episode.sav"
        val bytes = assertNotNull(javaClass.getResourceAsStream(name), name).use { it.readBytes() }
        assertEquals(digest, Hash.sha256(bytes).hex, name)
        val file = assertNotNull(SaveCodec.decode(bytes).getOrNull(), name)
        val saved = assertNotNull(file.current, name)
        assertEquals(INPUTS, saved.journal.inputs.size, name)
        assertEquals(revealed, saved.director.revealed, name)
        val results = file.season.results
        assertEquals(episode.dec(), results.size, name)
        val (title, pack) = sample(referenceId)
        val replay = ReplayCodes(title, pack, results.first()).journal()
        assertTrue(replay.inputs.any { it is Input.Fill }, name)
        val first = results.first().attempts
        assertTrue(first.any { it.presentation == Presentation.TOOL }, name)
        assertTrue(first.any { it.hints > NONE }, name)

        val disk = MemoryFileSpace()
        disk.files[AtomicStore.MAIN] = bytes
        SaveRig(AtomicStore(disk), title.manifest.id).use { rig ->
            val session = rig.open()
            try {
                val frame = session.state.value
                assertEquals(SessionStatus.PLAYING, frame.status, name)
                assertEquals(episode, session.world.episode.episode, name)
                val inventory = session.world.inventory
                val proof = inventory.playerPins.single()
                assertEquals(FIRST, proof.episode, name)
                assertTrue(first.any { proof.evidenceId in it.pins }, name)
                verifyPosition(session, saved, version == FIRST && episode == SIX, name)
            } finally {
                rig.close(session)
            }
        }
    }

    // Episode six changed structure after v1. Restart only that episode, retaining the carry.
    private fun verifyPosition(
        session: TitleSession,
        saved: CurrentEpisode,
        restart: Boolean,
        name: String,
    ) {
        val frame = session.state.value
        val installed = sample(referenceId, saved.key.episode).second
        assertEquals(restart, saved.structureHash != installed.header.structureHash, name)
        if (restart) {
            assertEquals(saved.carry.inventory.playerPins, session.world.inventory.playerPins, name)
            assertTrue(session.world.flags.containsAll(saved.carry.flags), name)
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, frame.notice, name)
            assertTrue(session.journal.inputs.isEmpty(), name)
        } else {
            assertNull(frame.notice, name)
            assertEquals(saved.journal, session.journal, name)
            assertEquals(saved.director.revealed, frame.director.revealed, name)
        }
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val FOUR = 4
        const val SIX = 6
        const val INPUTS = 12
        const val REVEAL_FOUR = 71
        const val REVEAL_SIX = 74
    }
}
