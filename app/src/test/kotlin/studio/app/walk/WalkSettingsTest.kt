package studio.app.walk

import org.junit.Test
import studio.engine.director.Pace

/** The first evening, held in three ways that are as far from the usual one as they can be. The plan stays the same. */
internal class WalkSettingsTest : WalkCase() {
    @Test fun `large writing at night in another alphabet and in a hurry`() =
        evening(HeldPhone("large, night, Hindi, fast", "hi", large = true, night = true) { it.copy(pace = Pace.FAST) })

    @Test fun `without movement or sound and with nothing to wait for`() =
        evening(
            HeldPhone("still, silent, Hinglish, at once", "hi-Latn") {
                it.copy(pace = Pace.INSTANT, reduceMotion = true, soundEnabled = false, haptics = false)
            },
        )

    /** Nobody touches the glass here: everything is done by its name, as a screen reader does it. */
    @Test fun `by names alone`() = evening(HeldPhone("spoken", spoken = true))

    private fun evening(held: HeldPhone) = WalkStage(frames, held).use { it.play(listOf(it.season().first())) }
}
