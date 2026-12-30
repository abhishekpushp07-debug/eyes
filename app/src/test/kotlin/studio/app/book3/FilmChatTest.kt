package studio.app.book3

import androidx.activity.ComponentDialog
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.SlicePlayer
import studio.app.disturb
import studio.app.labels
import studio.app.tapAt
import studio.engine.query.filmQuestion
import studio.engine.vm.Input
import studio.script.model.ir.Moment
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The film that Brae sends, in the conversation it was sent in, before anybody has asked about it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FilmApp::class, qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Frames of one film and bytes of memory.
internal class FilmChatTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun aTouchOnItsPictureRunsTheFilmAndBackIsTheSameLine() =
        frames.filmEvening {
            arrives()
            asksLater()
            val line = row()
            touched()
            window()
            wait("a film that runs") { shows(PAUSE) && !shows(STILLS) }
            val left = runsAndStops()
            back()
            assertEquals(line, row())
            touched()
            repeat(3) {
                settle(10)
                assertEquals(left, stands(), "it does not stand where he left it")
            }
        }

    /** A second of a film on the screen: neither its page nor the conversation below is composed again. */
    @Test
    fun aFilmThatRunsComposesNothing() =
        frames.filmEvening {
            arrives()
            asksLater()
            touched()
            window()
            wait("a film that runs") { shows(PAUSE) && !shows(STILLS) }
            settle(CONTROLS_GONE)
            val before = composed()
            settle(SOME)
            assertEquals(before, composed())
            runsAndStops()
            assertTrue(composed() > before, "nothing here counts what is composed")
        }

    private fun composed() = Recomposer.runningRecomposers.value.sumOf { it.changeCount }

    /** The question's page and the conversation's know the same place. */
    @Test
    fun theQuestionFindsItWhereTheConversationLeftIt() =
        frames.filmEvening {
            arrives()
            touched()
            val left = runsAndStops()
            back()
            toTheQuestion()
            assertTrue(shows(QUESTION))
            assertEquals(left, stands())
        }

    @Test
    fun aPhoneThatWasEndedComesBackToTheFilmAtItsPlace() =
        frames.filmEvening {
            arrives()
            touched()
            val left = runsAndStops()
            disturb(Disturbance.RECREATE) {
                wait("the film again") { page() != null && shows(PLAY) }
                assertEquals(left, stands())
            }
            back()
            staysAtHisLine()
        }

    /** The question had come before he touched the film. It does not open behind his back (decision 134). */
    @Test
    fun backLeadsToHisLineAndNotToTheQuestion() =
        frames.filmEvening {
            arrives()
            touched()
            settle(LONG)
            val left = stands()
            back()
            staysAtHisLine()
            toTheQuestion()
            assertTrue(stands() >= left, "the question does not go on where he was")
        }

    /** The next question is about the film that he looks at once more. It takes nothing out of his hand. */
    @Test
    fun aQuestionAboutTheFilmThatHeWatchesWaitsUntilHeHasSeenIt() =
        frames.filmEvening {
            arrives()
            val film = checkNotNull(session.filmQuestion(state)).films.single()
            session.playFrom(state, Input.Submit(0, Moment(film.id, 66))) { _, _ -> }
            wait("her word") { state.interaction == null }
            touched()
            reachDecision()
            settle(LONG)
            assertEquals(1, state.interaction?.index)
            assertTrue(page() != null, "the question has closed the film")
            back()
            staysAtHisLine("For how long is the van there?")
        }

    /** The question stands at the top and he before his film, however long he stays there. */
    private fun SlicePlayer.staysAtHisLine(question: String = QUESTION) {
        val line = row()
        settle(LONG)
        assertEquals(line, row())
        assertTrue(shows(question), "nothing tells him what is asked")
    }

    /** First with the film open over the conversation, then with the question about it. */
    @Test
    fun theSettingsLeaveTheFilmAsItWas() =
        frames.filmEvening {
            arrives()
            touched()
            val left = runsAndStops()
            settings()
            wait("the film again") { page() != null && shows(PLAY) }
            assertEquals(left, stands())
            back()
            toTheQuestion()
            assertEquals(left, stands())
            assertTrue(checkNotNull(strips().single().config[SemanticsActions.SetProgress].action)(HUNDREDTH))
            settle()
            settings()
            toTheQuestion()
            assertEquals(HUNDREDTH.toInt(), stands())
        }

    /** Nothing runs by itself, and with one that ran when the phone was ended neither. */
    @Test
    fun aFilmThatRanWhenThePhoneWasEndedStands() =
        frames.filmEvening {
            arrives()
            touched()
            settle(SOME)
            disturb(Disturbance.RECREATE) {
                wait("the film again") { page() != null && shows(PLAY) }
                val left = stands()
                assertTrue(left > MOVED, "$left")
                settle(30)
                assertEquals(left, stands())
            }
        }

    @Test
    fun withoutADecoderItIsItsStillsAndItsWords() =
        frames.filmEvening(bytes = 1_000_000_000) {
            arrives()
            touched()
            wait("a word about the stills") { shows(STILLS) }
            runsAndStops()
        }

    /** The row with its picture and its length. */
    private fun SlicePlayer.arrives() {
        reachDecision()
        settle(ARRIVAL)
        val line = row()
        picture("street-poster") { line.copy(bottom = line.top + line.width * SHAPE) }
        assertNull(page())
    }

    /** The question comes by itself once he has read its line. He puts it aside and looks at the film first. */
    private fun SlicePlayer.asksLater() {
        wait("the question") { shows(QUESTION) && !shows(ROW) }
        activity.onBackPressedDispatcher.onBackPressed()
        wait("the conversation") { shows(ROW) }
        settle(ARRIVAL)
    }

    private fun SlicePlayer.row(): Rect {
        wait("the film in the conversation") { all(ROW).size == 1 }
        val node = all(ROW).single()
        assertTrue(node.labels().any { "0:10" in it }, "${node.labels()}")
        return node.boundsInWindow
    }

    private fun SlicePlayer.touched() {
        activity.tapAt(row().center, "the film") { settle() }
        wait("its page") { page() != null && strips().size == 1 }
    }

    /** It has moved by itself since he touched it. */
    private fun SlicePlayer.runsAndStops(): Int {
        settle(SOME)
        press("stop", named(PAUSE))
        return stands().also { assertTrue(it > MOVED, "frame $it") }
    }

    private fun SlicePlayer.stands(): Int {
        val range = SemanticsProperties.ProgressBarRangeInfo
        wait("a film that stands") { strips().single().config.getOrNull(range) != null }
        return strips()
            .single()
            .config[range]
            .current
            .toInt()
    }

    private fun SlicePlayer.strips() = nodes().filter { SemanticsActions.SetProgress in it.config }

    private fun page() = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }

    /** It waits at the top. The first touch opens it, and there is its tool. Once open it stays open. */
    private fun SlicePlayer.toTheQuestion() {
        if (!shows("film")) press("the question", all(QUESTION).minBy { it.boundsInWindow.top })
        tap("its tool", "film")
        wait("the page of the question") { shows(QUESTION) && strips().size == 1 }
    }

    private fun SlicePlayer.settings() {
        host.openPlayerSettings()
        settle(ARRIVAL)
        assertNull(page())
        host.settingsVisible.value = false
        settle(ARRIVAL)
    }

    private fun SlicePlayer.back() {
        assertIs<ComponentDialog>(page()).onBackPressedDispatcher.onBackPressed()
        wait("the conversation") { page() == null }
        settle()
    }

    private companion object {
        const val QUESTION = "When has the man with the hat left?"
        const val ROW = "Video 0:10"
        const val SHAPE = 9f / 16
        const val PLAY = "Play"
        const val HUNDREDTH = 100f

        /** Turns of the screen until everything has come to rest. */
        const val ARRIVAL = 30

        /** Turns of the screen that he watches, and what a film has moved by then at the least. */
        const val SOME = 60
        const val LONG = 240
        const val CONTROLS_GONE = 200
        const val MOVED = 5
        const val PAUSE = "Pause"
    }
}
