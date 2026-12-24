package studio.ui.phone

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import studio.engine.SessionDigest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
internal class NavigationDigestTest {
    @Test
    fun everyNavigationStepPreservesTheActualEngineDigestAndJournal() {
        val states = mutableListOf<Pair<String,Int>>()
        NavigationWalk().play { states.add(SessionDigest.current(it) to SessionDigest.accepted(it)) }
        assertEquals(15, states.size)
        assertEquals(1, states.distinct().size)
        assertEquals(0, states.first().second)
    }
}
