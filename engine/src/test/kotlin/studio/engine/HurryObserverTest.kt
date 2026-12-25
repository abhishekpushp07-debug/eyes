package studio.engine

import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import kotlin.test.Test
import kotlin.test.assertEquals

internal class HurryObserverTest {
    @Test
    fun onlyLiveDebugReaderReportsAttemptsAndOldDetachIsHarmless() {
        var hits = NONE
        SaveRig(AtomicStore(MemoryFileSpace()), debug = true).use { rig ->
            val session = rig.open()
            val old = session.observeHurryAttempts { error("Replaced listener") }
            val live = session.observeHurryAttempts { hits++ }
            old.close()
            session.intent(Intent.Resume)
            session.intent(Intent.Hurry)
            assertEquals(ONCE, hits)
            live.close()
            session.intent(Intent.Hurry)
            assertEquals(ONCE, hits)
            session.observeHurryAttempts { hits++ }
            rig.close(session)
            session.intent(Intent.Hurry)
            session.observeHurryAttempts { hits++ }
            session.intent(Intent.Hurry)
        }
        SaveRig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            session.observeHurryAttempts { hits++ }
            session.intent(Intent.Hurry)
            rig.close(session)
        }
        assertEquals(ONCE, hits)
    }
}

private const val NONE = 0
private const val ONCE = 1
