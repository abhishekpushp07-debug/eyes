package studio.app.book3

import android.hardware.Sensor
import android.hardware.SensorManager
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.SensorBuilder
import studio.app.ActivityFrames
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import kotlin.test.assertTrue

/**
 * He takes a paper out of Files into his hand. What was pressed into it has to come out under the lamp, and the lamp has to go
 * with the phone. Both reach the sheet from the app alone, by P59Wiring (honest-4). Only [FilmApp] opens pictures in a test.
 */
@Suppress("MagicNumber") // Looks and frames.
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = FilmApp::class,
    qualifiers = "w360dp-h740dp-mdpi",
)
internal class PaperFromFilesTest {
    @get:Rule val frames = ActivityFrames()

    /** A weak phone shows the three stills. */
    @Test
    fun aLowLampBringsTheNumberOutOfThePad() = numberComes("LOW")

    @Test
    fun soItDoesOnAPhoneThatDrawsTheLightItself() = numberComes("STANDARD")

    @Test
    fun theLampGoesWithThePhoneUntilHePutsThePaperDown() =
        withThePadInHisHand("STANDARD") {
            val sensors = shadowOf(activity.getSystemService(SensorManager::class.java))
            assertTrue(sensors.listeners.isNotEmpty(), "Nobody asks how he holds the phone")
            tap("away with it", "Put down")
            assertTrue(sensors.listeners.isEmpty(), "The sensor goes on for nobody")
        }

    private fun numberComes(tier: String) =
        withThePadInHisHand(tier) {
            val flat = number()
            tap("a low lamp", "Low lamp on the left")
            var away = 0.0
            // The stills come from the disk of this computer, and nobody knows in which frame.
            repeat(LOOKS) {
                settle(WHILE)
                away = maxOf(away, number().awayFrom(flat))
            }
            assertTrue(away > SEEN, "The number stays hidden: $away")
        }

    private fun withThePadInHisHand(
        tier: String,
        game: SlicePlayer.() -> Unit,
    ) = SlicePlayer(frames).use { player ->
        player.host.forcedTier.value = tier
        val sensors = player.activity.getSystemService(SensorManager::class.java)
        shadowOf(sensors).addSensor(SensorBuilder.newBuilder().setType(Sensor.TYPE_GAME_ROTATION_VECTOR).build())
        player.openParcel()
        player.reachDecision()
        repeat(STEPS) {
            val here = player.nodes()
            if (here.any { "Put down" in it.labels() }) return@repeat
            val door =
                WAY.firstNotNullOfOrNull { name ->
                    here.lastOrNull {
                        it.action() != null &&
                            it.labels().any { word -> word.substringBefore(',') == name }
                    }
                }
            if (door == null) player.back() else player.press("the way to the pad", door)
            player.settle(FEW_FRAMES)
        }
        runCatching { player.wait("the picture of the pad") { player.nodes().none { "Unavailable" in it.labels() } } }
            .onFailure {
                throw AssertionError(
                    "${it.message}: ${player.nodes().flatMap { node ->
                        node.labels()
                    }}",
                    it,
                )
            }
        player.settle(WHILE)
        player.game()
    }

    /** The pad is told by its title, and what is written on it comes after that. */
    private fun SlicePlayer.number() =
        draw(nodes().last { node -> node.labels().any { it.startsWith(PAD) } }.boundsInWindow)

    private companion object {
        const val PAD = "Top sheet of the pad"

        /** Read from its end: home, the folder, the paper, the word at its foot. The chat has the name of the folder. */
        val WAY = listOf("Lift", PAD, "Files", "Counter")
        const val STEPS = 12
        const val WHILE = 40
        const val LOOKS = 5
        const val SEEN = 1.0
    }
}
