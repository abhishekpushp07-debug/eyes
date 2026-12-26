package studio.app

import org.junit.Test
import java.lang.ref.Reference
import kotlin.test.assertEquals
import kotlin.test.assertNotSame

internal class WatchedTest {
    @Test
    fun recompositionCountsEachLiveInstanceOncePerLabel() {
        val watched = Watched()
        val original = Player("audio")
        val replacement = original.copy()
        assertEquals(original, replacement)
        assertNotSame(original, replacement)
        try {
            watched.add(PLAYER, original)
            watched.add(PLAYER, original)
            assertEquals(mapOf(PLAYER to ONE), watched.retained())

            watched.add(PLAYER, replacement)
            watched.add(PLAYER, original)
            watched.add(PLAYER, replacement)
            assertEquals(mapOf(PLAYER to TWO), watched.retained())

            watched.add(SESSION, original)
            watched.add(SESSION, original)
            assertEquals(mapOf(PLAYER to TWO, SESSION to ONE), watched.retained())
        } finally {
            Reference.reachabilityFence(original)
            Reference.reachabilityFence(replacement)
        }
    }

    private data class Player(
        val channel: String,
    )

    private companion object {
        const val PLAYER = "player"
        const val SESSION = "session"
        const val ONE = 1
        const val TWO = 2
    }
}
