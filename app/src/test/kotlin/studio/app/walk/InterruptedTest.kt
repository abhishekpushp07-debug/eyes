package studio.app.walk

import org.junit.Test

internal class InterruptedTest : WalkCase() {
    /** At every answer another one: a new process, a turned phone, half a window, large writing, the night, an hour asleep. */
    @Test fun `an evening that is interrupted at every answer ends where the quiet one ends`() =
        stage { it.play(it.season(), atStop = listOf(Interrupted(it.player))) }
}
