package studio.app

import org.junit.Test
import studio.kernel.TitleId
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class RootStateTest {
    @Test
    fun restoreBootsOnlyAValidatedIdAndIgnoresStaleCompletions() {
        val id = TitleId("sample")
        val hub = RootState.Hub()
        val opening = hub.next(RootEvent.Open(id))
        assertEquals(RootState.Booting(id), opening)
        assertEquals(opening, RootState.restore(opening.savedId))
        assertSame(opening, opening.next(RootEvent.Open(id)))
        assertSame(opening, opening.next(RootEvent.Failed(TitleId("other"), "Unavailable")))
        val failed = assertIs<RootState.Hub>(opening.next(RootEvent.Failed(id, "Unavailable")))
        assertEquals("Unavailable", failed.message)
        assertEquals(id, failed.failedTitle)
        assertNull(failed.savedId)
        assertEquals(hub, opening.next(RootEvent.Exit))
        assertEquals(hub, RootState.restore("../bad"))
        assertEquals(hub, RootState.restore(null))
    }
}
