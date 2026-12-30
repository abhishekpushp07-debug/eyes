package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.InterruptionApp
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.chat
import studio.app.disturb
import studio.app.visibleAtCheckpoint
import studio.engine.session.Intent
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Words
import studio.script.model.words.P62Words
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** He has pulled a voice note open and found a place in it. Whatever takes the phone off the screen, he finds both again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi", application = InterruptionApp::class)
internal class BenchRoadsTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun whateverTakesThePhoneAwayTheBenchLiesOpenWhereHeLeftIt() =
        atTheNote { player ->
            assertEquals(true, assertNotNull(player.handle())())
            player.settle(PAGE)
            for ((step, road) in roads.entries.withIndex()) {
                val before = player.place()
                val strip = assertNotNull(player.strip(), road.key)
                assertEquals(true, strip.config[SemanticsActions.SetProgress].action?.invoke(step + FIRST_S))
                player.settle(PAGE)
                val found = player.place()
                assertNotEquals(before, found, road.key)
                road.value(player)
                if (player.state.director.locked) player.session.intent(Intent.Unlock())
                player.settle(PAGE)
                assertEquals(found, player.place(), road.key)
                player.back()
                assertNull(player.place(), "${road.key}: Back closes the page and nothing behind it")
                // Other notes have come meanwhile. Whichever he pulls now, its page opens.
                assertEquals(true, assertNotNull(player.handle(), road.key)())
                player.settle(PAGE)
                assertNotNull(player.place(), road.key)
            }
            player.back()
            for ((name, road) in roads) {
                road(player)
                player.settle(PAGE)
                assertNull(player.place(), "$name: he has closed it himself")
            }
        }

    /** He begins the evening again. The note comes again too, and nobody has touched its bench yet. */
    @Test
    fun anEveningThatHeBeginsAgainKnowsNothingOfTheOldBench() =
        atTheNote { player ->
            assertEquals(true, assertNotNull(player.handle())())
            player.settle(PAGE)
            val fresh = assertNotNull(player.place())
            val strip = assertNotNull(player.strip())
            assertEquals(true, strip.config[SemanticsActions.SetProgress].action?.invoke(FIRST_S))
            player.settle(PAGE)
            assertNotEquals(fresh, player.place())
            val name = player.title.manifest.name
            val old = player.session
            player.host.exit()
            player.advanceUntil("the library") { player.host.state.value is RootState.Hub }
            var begun = false
            player.host.scope.launch { begun = player.host.restart(NOTES) }
            player.advanceUntil("a new beginning") { begun }
            player.openParcel(name)
            player.settle(PAGE)
            assertNotEquals(old, player.session)
            assertNull(player.place(), "The old page lies over the new evening")
            player.toTheNote()
            assertEquals(true, assertNotNull(player.handle())())
            player.settle(PAGE)
            assertEquals(fresh, player.place())
        }

    private fun SlicePlayer.back() {
        activity.onBackPressedDispatcher.onBackPressed()
        settle(PAGE)
    }

    private fun atTheNote(play: (SlicePlayer) -> Unit) =
        SlicePlayer(frames).use { player ->
            player.boot(NOTES)
            player.toTheNote()
            play(player)
        }

    private fun SlicePlayer.toTheNote() {
        advanceUntil("the lock") {
            state.director.notices
                .isNotEmpty()
        }
        session.intent(Intent.Unlock())
        chat(ThreadId("una"))
        advanceUntil("the note") { handle() != null }
    }

    /** The pull on a voice note, as a screen reader offers it. */
    private fun SlicePlayer.handle(): (() -> Boolean)? =
        nodes()
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label == word(P62Words.APART) }
            ?.action

    private fun SlicePlayer.strip() =
        nodes().filter { it.visibleAtCheckpoint() }.firstOrNull {
            word(P62Words.PLACE) in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }

    private fun SlicePlayer.place(): String? = strip()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun word(key: String) = Words.of("en").text(key)

    private companion object {
        val NOTES = TitleId("p62")
        const val PAGE = 40
        const val FIRST_S = 2.5f
        val roads: Map<String, (SlicePlayer) -> Unit> =
            mapOf(
                "The phone is turned" to { it.disturb(Disturbance.ROTATE) {} },
                "The settings" to {
                    it.host.openPlayerSettings()
                    it.settle(PAGE)
                    it.host.settingsVisible.value = false
                },
                "An hour away" to { it.disturb(Disturbance.BACKGROUND_HOUR) {} },
                "The app is ended" to { it.disturb(Disturbance.RECREATE) {} },
                "The library" to {
                    val name = it.title.manifest.name
                    it.host.exit()
                    it.advanceUntil("the library") { it.host.state.value is RootState.Hub }
                    it.openParcel(name)
                },
            )
    }
}
