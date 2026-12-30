package studio.app.walk

import org.junit.Test
import kotlin.test.assertTrue

internal class CuriousTest : WalkCase() {
    @Test fun `who looks around at every answer lives the same evening`() =
        stage {
            val curious = Curious(it.player, it.finger, SEED)
            it.play(it.season(), atStop = listOf(curious, WalkSave(it.player)))
            assertTrue(curious.seen.size > SOME, "He has only opened ${curious.seen}")
        }

    private companion object {
        const val SEED = 5L
        const val SOME = 3
    }
}
