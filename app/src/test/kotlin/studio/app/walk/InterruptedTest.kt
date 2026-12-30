package studio.app.walk

import org.junit.Test

internal class InterruptedTest : WalkCase() {
    /** At every answer another one: a new process, a turned phone, half a window, large writing, the night, an hour asleep. */
    @Test fun `an evening that is interrupted at every answer ends where the quiet one ends`() =
        stage { it.play(it.season(), atStop = listOf(Interrupted(it.player))) }

    /** Whoever has gone back too often stands in the library, and finds the evening there as he left it. */
    @Test fun `back at the wrong moment costs nothing`() =
        stage { stage ->
            val back =
                AtStop { _, answer ->
                    repeat(answer % MOST.inc()) { stage.glass.back() }
                    stage.enter()
                }
            stage.play(stage.season(), atStop = listOf(back, WalkSave(stage.player)))
        }

    private companion object {
        const val MOST = 3
    }
}
