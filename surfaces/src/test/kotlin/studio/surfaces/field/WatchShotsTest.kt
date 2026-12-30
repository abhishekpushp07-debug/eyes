package studio.surfaces.field

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The places of a roll.
internal class WatchShotsTest {
    private val frames = GateSample.watch.sights.map { it.frame }

    @Test
    fun running() = shot("field-watch-running", GateSample.scene(elapsedMs = VAN))

    @Test
    fun oneKept() = shot("field-watch-kept", GateSample.scene(frames.take(1), DOOR).also { it.press() })

    @Test
    fun rollFull() = shot("field-watch-full", GateSample.scene(frames.take(GateSample.watch.shots), AGAIN))

    @Test
    fun over() = shot("field-watch-over", GateSample.scene(frames.take(1), GateSample.scene().line.durationMs))

    @Test
    fun lookingBack() =
        shot("field-watch-look", GateSample.scene(frames.take(2), DOOR).also { it.open(frames.first()) })

    @Test
    fun layingDown() = shot("field-watch-down", GateSample.scene(frames.take(2), DOOR).also { it.ask(open = true) })

    private fun shot(
        name: String,
        watch: Watch,
    ) = fieldShots(name) { watchScene(watch, PROMPT, GateSample.stills) {} }

    private companion object {
        const val PROMPT = "Watch the gate. Bring back the picture that shows who has a key."
        const val VAN = 21_000L
        const val DOOR = 41_000L
        const val AGAIN = 61_000L
    }
}
