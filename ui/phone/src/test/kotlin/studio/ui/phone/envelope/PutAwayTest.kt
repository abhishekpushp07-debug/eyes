package studio.ui.phone.envelope

import androidx.compose.runtime.saveable.SaverScope
import studio.engine.query.CaseFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class PutAwayTest {
    private val first = CaseFile.Envelope("a", ONE, null, "It was Tarn.")

    @Test
    fun eachOneIsShownOnce() {
        val drawer = PutAway()
        drawer.see(first)
        assertEquals(first, drawer.shown)
        drawer.done()
        drawer.see(first)
        drawer.see(null)
        assertNull(drawer.shown)
        drawer.see(first.copy(id = "b"))
        assertEquals("b", drawer.shown?.id)
    }

    @Test
    fun itStaysWhenTheStoryGoesOnBeneathIt() {
        val drawer = PutAway()
        drawer.see(first)
        drawer.see(null)
        assertEquals(first, drawer.shown)
    }

    @Test
    fun whoLostTheAppInTheMiddleDoesNotSeeItAgain() {
        val drawer = PutAway()
        drawer.see(first)
        val kept = assertNotNull(with(PutAway.saver) { SaverScope { true }.save(drawer) })
        val back = assertNotNull(PutAway.saver.restore(kept))
        back.see(first)
        assertNull(back.shown)
    }

    @Test
    fun anEnvelopeWithoutHisWordsIsNotOneThatHeClosesNow() {
        val drawer = PutAway()
        drawer.see(first.copy(said = null))
        assertNull(drawer.shown)
    }

    private companion object {
        const val ONE = 1
    }
}
