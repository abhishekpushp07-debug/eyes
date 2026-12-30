package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.InterruptionApp
import studio.app.RootState
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.disturb
import studio.app.labels
import kotlin.test.assertEquals

/**
 * He is in the middle of a question and goes away, on every road the phone has. What he laid out waits as he left it (decision 133).
 * The tool is the one that compares two notes. It does nothing for this but `rememberSaveable`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = InterruptionApp::class,
    qualifiers = "w360dp-h740dp-mdpi",
)
internal class ToolRoadsTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun whereverHeGoesTheLettersHeCutLieThereWhenHeComesBack() =
        atTheNotes { player ->
            for (trait in listOf("Tail of the g", "Dot of the i")) repeat(BOTH) { player.liftOut(trait) }
            val laid = player.strip()
            assertEquals(BOTH, laid.size, "$laid")
            for ((road, go) in roads) {
                go(player)
                player.openTable(NOTE)
                assertEquals(laid, player.strip(), road)
            }
        }

    @Test
    fun whatHeTookOffHimselfDoesNotComeBack() =
        atTheNotes { player ->
            repeat(BOTH) { player.liftOut("Tail of the g") }
            player.say("Take off")
            for ((road, go) in roads) {
                go(player)
                player.openTable(NOTE)
                assertEquals(emptyList(), player.strip(), road)
            }
        }

    private fun atTheNotes(game: (SlicePlayer) -> Unit) =
        SlicePlayer(frames).use { player ->
            player.openParcel()
            player.reachDecision()
            player.openTable(NOTE)
            game(player)
        }

    private fun SlicePlayer.strip() = nodes().flatMap { it.labels() }.filter { "Take off" in it }

    private companion object {
        const val BOTH = 2
        const val NOTE = "Note without a name"
        val roads: Map<String, (SlicePlayer) -> Unit> =
            mapOf(
                "Back, to look something up" to { it.back() },
                "The settings" to {
                    it.host.openPlayerSettings()
                    it.settle(PAGE)
                    it.host.settingsVisible.value = false
                    it.settle(PAGE)
                },
                "The library" to {
                    it.host.exit()
                    it.advanceUntil("the library") { it.host.state.value is RootState.Hub }
                    it.openParcel()
                },
                "The phone is turned" to { it.disturb(Disturbance.ROTATE) {} },
                "An hour away" to { it.disturb(Disturbance.BACKGROUND_HOUR) {} },
                "The app is ended with the table open" to { it.disturb(Disturbance.RECREATE) {} },
            )
        const val PAGE = 30

        fun SlicePlayer.back() {
            activity.onBackPressedDispatcher.onBackPressed()
            settle(PAGE)
        }
    }
}
