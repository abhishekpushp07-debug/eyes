package studio.app.walk

import org.junit.Test

internal class WalkSaveTest : WalkCase() {
    /** Each answer is on the disc before the next is given, and the second evening finds what the first has left. */
    @Test fun `after every answer the disc gives the same evening back`() =
        stage { it.play(it.season(), atStop = listOf(WalkSave(it.player))) }
}
