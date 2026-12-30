package studio.app.walk

import org.junit.Test

/** The practice title on the real screens, as the machine for every other title. */
internal class WalkTest : WalkCase() {
    @Test fun `the season of the practice title on its best road is the engine's season`() =
        stage {
            it.play(
                it.season(),
            )
        }
}
