package studio.app.walk

import org.junit.Test
import org.robolectric.annotation.Config
import studio.app.Disturbance
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.disturb
import studio.kernel.TitleId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** He searches for something, goes away on every road the phone has, and his search stands there when he comes back (kill-2). */
@Config(application = SearchKeptTest.App::class, qualifiers = "w360dp-h568dp-mdpi")
internal class SearchKeptTest : WalkCase() {
    @Test fun `whatever road he takes his search waits as he left it`() = atTheSearch { it.search() }

    /** The field, the three filters and the way to answer have to be under his finger, and no road may cost him the letters. */
    @Test fun `in letters of twice their size he sets the same search and finds it again`() =
        atTheSearch { stage ->
            stage.letters(TWICE)
            stage.search()
            stage.letters(ONCE)
        }

    private fun atTheSearch(play: (WalkStage) -> Unit) =
        stage { stage ->
            val plan = stage.title.evening(FIRST)
            val question = plan.pack.interactions.indexOfLast { it.tool == "search" }
            var asked = false
            val eyes =
                AtStop { _, _ ->
                    val now = stage.player.state.interaction
                    if (now?.index == question) {
                        asked = true
                        play(stage)
                    }
                }
            stage.play(listOf(plan), atStop = listOf(eyes))
            assertTrue(asked, "Nobody was asked to search")
        }

    private fun WalkStage.search() {
        openSearch()
        glass.type(field(), "hat")
        glass.press(
            glass.await("the filter of the conversations") {
                shown.firstOrNull {
                    it.tells(CHAT) &&
                        Can.PRESS in it.can
                }
            },
        )
        glass.pause(LOOK)
        val set = standing()
        assertTrue("hat" in set.first && set.second.isNotEmpty(), "$set")
        glass.picture("search")
        val small = glass.shown.filter { Can.PRESS in it.can && minOf(it.bounds.width, it.bounds.height) < FINGER }
        assertEquals(emptyList(), small.map { it.words to it.bounds })
        for ((road, go) in roads) {
            go(this)
            openSearch()
            assertEquals(set, standing(), road)
        }
        glass.back()
    }

    /** What is typed, and which filters are chosen. */
    private fun WalkStage.standing(): Pair<List<String>, List<List<String>>> =
        field().words to glass.shown.filter { it.selected == true }.map { it.words }

    private fun WalkStage.field(): Seen = glass.await("the search field") { shown.firstOrNull { Can.TYPE in it.can } }

    /** From its introduction or from the bar, until the field is there. */
    private fun WalkStage.openSearch() {
        repeat(DOORS) {
            glass.pause(LOOK)
            if (glass.shown.any { Can.TYPE in it.can }) return
            glass.press(
                glass.await("the way into the search") {
                    button(TOOL) ?: shown.lastOrNull { it.tells(ASKS) && Can.PRESS in it.can }
                },
            )
        }
        glass.pause(LOOK)
    }

    internal class App : WalkApp(TitleId("mini"))

    private companion object {
        const val FIRST = 1
        const val DOORS = 4
        const val ONCE = 1f
        const val TWICE = 2f
        const val FINGER = 48f
        const val LOOK = 700L
        const val TOOL = "FIND"
        const val ASKS = "Search the old exchange"
        const val CHAT = "Conversation"

        val roads: Map<String, (WalkStage) -> Unit> =
            mapOf(
                "Back" to { it.glass.back() },
                "The settings" to { it.player.settings() },
                "The library" to {
                    it.player.host.exit()
                    it.player.advanceUntil("the library") { it.player.host.state.value is RootState.Hub }
                    it.enter()
                },
                "The phone is turned" to { it.player.disturb(Disturbance.ROTATE) {} },
                "An hour away" to { it.player.disturb(Disturbance.BACKGROUND_HOUR) {} },
                "The app is ended" to { it.player.disturb(Disturbance.RECREATE) {} },
            )

        private const val PAGE = 30

        private fun SlicePlayer.settings() {
            host.openPlayerSettings()
            settle(PAGE)
            host.settingsVisible.value = false
            settle(PAGE)
        }
    }
}
