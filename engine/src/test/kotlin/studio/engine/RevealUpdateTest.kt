package studio.engine

import studio.engine.save.AtomicStore
import studio.engine.session.SessionNotice
import studio.engine.session.SessionStatus
import studio.kernel.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RevealUpdateTest {
    @Test
    fun aShorterReplayWithTheSamePackHashRestartsOnceInsteadOfLockingOutThePlayer() {
        val file = miniSave()
        val episode = assertNotNull(file.current)
        val point = episode.director
        val ahead = episode.copy(director = point.copy(revealed = point.revealed.inc()))
        val store = AtomicStore(MemoryFileSpace())
        assertIs<Outcome.Ok<Unit>>(store.save(file.copy(current = ahead)))
        SaveRig(store).use { rig ->
            val session = rig.open()
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, session.state.value.notice)
            assertTrue(session.journal.inputs.isEmpty())
            rig.close(session)
            val reopened = rig.open()
            assertNull(reopened.state.value.notice)
            assertTrue(reopened.journal.inputs.isEmpty())
            rig.close(reopened)
        }
    }
}
