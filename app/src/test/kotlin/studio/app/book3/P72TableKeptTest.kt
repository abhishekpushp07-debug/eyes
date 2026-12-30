package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.action
import studio.app.labels
import studio.engine.query.Cases
import studio.engine.session.PackSource
import studio.engine.vm.Input
import studio.kernel.TitleId
import studio.script.model.Words
import studio.script.model.words.P72Words
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val EVENING = TitleId("p72")

internal class KeptTableApp : FrameApp() {
    override fun source(): PackSource = TestPacks(listOf(EVENING))
}

/** The real app from its library to a case that is half laid, and away from it on two ways that make the phone anew. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = KeptTableApp::class, qualifiers = "w360dp-h640dp-xhdpi")
internal class P72TableKeptTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun theSettingsAndTheLibraryLeaveHisPapersOnTheTable() =
        SlicePlayer(frames).use { player ->
            with(player) {
                boot(EVENING)
                toTheCase()
                openTheCase()
                PAPERS.forEach { lay(it) }
                assertEquals(PAPERS, laid())
                // He is on his way to a third one, and the letters are too small for him.
                tap("one more", words.text(P72Words.LAY))
                tap("to his phone", words.text(P72Words.FETCH))
                settle(STILL)
                host.openPlayerSettings()
                settle(STILL)
                assertTrue(host.settingsVisible.value && laid().isEmpty())
                activity.onBackPressedDispatcher.onBackPressed()
                advanceUntil("the phone again") { !host.settingsVisible.value }
                openTheCase()
                assertEquals(PAPERS, laid(), "the settings have cleared his table")

                host.exit()
                advanceUntil("the library") { host.state.value is RootState.Hub }
                settle(STILL)
                host.open(EVENING)
                advanceUntil("the title again") { host.state.value is RootState.InTitle && host.title.value != null }
                settle(STILL + STILL)
                if (state.decisionContext == null) reachDecision()
                openTheCase()
                assertEquals(PAPERS, laid(), "the library has cleared his table")

                tap("he says it", words.text(P72Words.SAY, "name" to checkNotNull(Cases.board(state)).listener))
                advanceUntil("the story goes on") { state.interaction == null }
                assertNull(state.viewState.player.laid.firstOrNull(), "it is answered")
            }
        }

    private fun SlicePlayer.toTheCase() {
        repeat(QUESTIONS) {
            reachDecision()
            settle(STILL)
            val now = state
            val asked = now.interaction
            if (asked?.tool == Cases.KIND) return
            val open = asked?.options?.firstOrNull { !it.tried }
            val input = if (asked == null || open == null) Input.Send else Input.Choose(asked.index, open.index)
            session.playFrom(now, input) { _, _ -> }
            settle(STILL)
        }
        error("Nobody asked for a case")
    }

    /** The first time a sheet brings him the tool, later the question itself does. */
    private fun SlicePlayer.openTheCase() {
        settle(STILL)
        val asked = checkNotNull(Cases.board(state)).asked
        repeat(DOORS) {
            if (words.text(P72Words.LAY) in seen()) return
            val door = nodes().lastOrNull { it.action() != null && it.labels().any { l -> TOOL in l || asked in l } }
            press("the case", checkNotNull(door) { "No way to the case in ${seen()}: ${state.director}" })
            settle(STILL)
        }
        assertTrue(words.text(P72Words.LAY) in seen(), "${seen()}")
    }

    private fun SlicePlayer.lay(paper: String) {
        tap("a paper", words.text(P72Words.LAY))
        settle(STILL)
        press(paper, nodes().last { node -> node.labels().any { paper in it } && node.action() != null })
        settle(STILL)
    }

    /** What lies there says how it is taken away. */
    private fun SlicePlayer.laid() = PAPERS.filter { words.text(P72Words.TAKE, "paper" to it) in seen() }

    private fun SlicePlayer.seen(): Set<String> = nodes().flatMapTo(mutableSetOf()) { it.labels() }

    private companion object {
        val words = Words.of("en")

        /** The tag and the sheet hold the case together. */
        val PAPERS = listOf("A key tag", "Sign-in sheet")
        const val TOOL = "CASE"
        const val QUESTIONS = 12

        /** The bar opens first, and then it shows the tool. */
        const val DOORS = 3
        const val STILL = 60
    }
}
