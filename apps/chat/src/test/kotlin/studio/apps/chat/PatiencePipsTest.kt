package studio.apps.chat

import studio.apps.chat.proof.PatiencePips
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class PatiencePipsTest {
    @Test
    fun pipsAppearOnFirstLossAndRespectTheTitle() {
        assertNull(PatiencePips.project(FULL, FULL, hidden = false, open = true))
        assertNull(PatiencePips.project(FULL, LESS, hidden = true, open = true))
        assertNull(PatiencePips.project(FULL, LESS, hidden = false, open = false))
        assertEquals(PatiencePips(LESS, FULL), PatiencePips.project(FULL, LESS, hidden = false, open = true))
        assertEquals(PatiencePips(EMPTY, FULL), PatiencePips.project(FULL, EMPTY, hidden = false, open = true))
    }

    private companion object {
        const val FULL = 3
        const val LESS = 2
        const val EMPTY = 0
    }
}
