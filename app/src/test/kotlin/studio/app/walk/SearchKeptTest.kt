package studio.app.walk

import org.junit.Test
import org.robolectric.annotation.Config
import studio.app.Disturbance
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.disturb
import studio.kernel.TitleId
import studio.sim.walk.WalkPlan
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** He searches for something, goes away on every road the phone has, and his search stands there when he comes back (kill-2). */
@Config(application = SearchKeptTest.App::class, qualifiers = "w360dp-h568dp-mdpi")
internal class SearchKeptTest : WalkCase() {
    @Test fun `whatever road he takes his search waits as he left it`() =
        stage { stage ->
            val plan = stage.title.evening(FIRST)
            val question = plan.pack.interactions.indexOfLast { it.tool == "search" }
            var asked = false
            val eyes =
                object : AtStop {
                    override fun stop(
                        plan: WalkPlan,
                        answer: Int,
                    ) {
                        if (stage.player.state.interaction
                                ?.index != question
                        ) {
                            return
                        }
                        asked = true
                        stage.search()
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
