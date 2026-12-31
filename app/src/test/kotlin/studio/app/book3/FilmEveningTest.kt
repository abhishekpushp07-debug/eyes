package studio.app.book3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.openTool
import studio.app.tapAt
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * One evening with the title `p54` in the whole app: the shelf, the story, the tool that the phone opens by itself, its
 * pages and the hand on them. Nothing is replaced but the decoder and the window it draws into.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FilmApp::class, qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Frames of the films and places in their pictures.
internal class FilmEveningTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun aFilmOpensOnItsPosterMovesAndTakesTheMoment() = frames.filmEvening { aMoment() }

    @Test
    fun everyQuestionAboutAFilmAndAWallCanBeAnswered() = frames.filmEvening { answersAll() }

    /** Nobody may stand still because his phone is small and his letters are large. */
    @Test
    @Config(qualifiers = "w360dp-h568dp-mdpi", fontScale = 2f)
    fun everyQuestionCanBeAnsweredOnTheSmallestPhoneWithTheLargestLetters() = frames.filmEvening { answersAll() }

    private fun SlicePlayer.answersAll() {
        aMoment()
        aStretch()
        aThing()
        aThingInTwoTakes()
        aHole()
        aWay()
        reachDecision()
        val told = told()
        for (right in RIGHT) assertTrue(right in told, "\"$right\" is not in $told")
    }

    /** The first film. It stands on its poster, and once there is a window for it, it moves. */
    private fun SlicePlayer.aMoment() {
        asked("When has the man with the hat left?")
        picture("street-poster") { named("A man in a pale coat").boundsInWindow }
        wait("a word about the stills") { shows(STILLS) }
        window()
        wait("a film that moves") { !shows(STILLS) }
        strip(66)
        give("This moment")
    }

    private fun SlicePlayer.aStretch() {
        asked("For how long is the van there?")
        strip(90)
        tap("from", "From here")
        strip(117)
        tap("to", "To here")
        give(ANSWER)
    }

    private fun SlicePlayer.aThing() {
        asked("Who carries something?")
        strip(75)
        touch("A woman with a yellow box", 0.49f, 0.35f)
        give(ANSWER)
    }

    private fun SlicePlayer.aThingInTwoTakes() {
        asked("What has moved?")
        assertTrue(shows("The same room and the same man"), "the second take is missing")
        touch("A room with shelves", 0.66f, 0.73f)
        give(ANSWER)
    }

    /** The clock of the store runs four minutes fast and hides the hole. */
    private fun SlicePlayer.aHole() {
        asked("Which minutes did nobody film?")
        picture("street-quiet") { front("Street") }
        assertTrue(!shows(NOBODY), "the hole is there before anybody has looked for it")
        repeat(4) { act("Store", "1 min 00 s back") }
        press("hole", named(NOBODY))
        give(ANSWER)
    }

    private fun SlicePlayer.aWay() {
        asked("Where does he go from the street?")
        for ((exit, camera) in listOf("Right" to "Yard", "Door" to "Store")) {
            tap("out", "Way out: $exit")
            tap("into", "Look in $camera")
        }
        give(ANSWER)
    }

    private fun SlicePlayer.asked(question: String) {
        reachDecision()
        settle()
        assertEquals(question, state.interaction?.prompt)
        openTool()
        assertTrue(shows(question), "no page asks \"$question\"")
    }

    /** The touch asks once more, and the second one gives it. */
    private fun SlicePlayer.give(label: String) {
        val before = state.committedInputs
        tap("answer", label)
        tap("sure", "Confirm")
        wait("the answer to ${before.inc()}") { state.committedInputs > before || state.lastRejection != null }
        assertNull(state.lastRejection)
        settle()
    }

    private fun SlicePlayer.told(): List<String> {
        val only = title.cast.threads.single()
        return state.view
            .items(OpContext.InThread(only.id))
            .mapNotNull { ((it as? Item.Bubble)?.body as? Body.Text)?.text }
    }

    /** The camera in front is larger than its lane. */
    private fun SlicePlayer.front(camera: String): Rect = all(camera).map { it.boundsInWindow }.maxBy { it.height }

    private fun SlicePlayer.strip(frame: Int) {
        val strip = nodes().single { SemanticsActions.SetProgress in it.config }
        assertTrue(checkNotNull(strip.config[SemanticsActions.SetProgress].action)(frame.toFloat()))
        settle()
    }

    private fun SlicePlayer.act(
        camera: String,
        name: String,
    ) {
        val actions = all(camera).firstNotNullOf { it.config.getOrNull(SemanticsActions.CustomActions) }
        assertTrue(actions.single { it.label == name }.action())
        settle()
    }

    /** A finger on this place of a picture. */
    private fun SlicePlayer.touch(
        picture: String,
        x: Float,
        y: Float,
    ) {
        val box = named(picture).boundsInWindow
        activity.tapAt(Offset(box.left + box.width * x, box.top + box.height * y), "a place in $picture") { settle() }
        settle()
    }

    private companion object {
        const val ANSWER = "This is my answer"
        const val NOBODY = "17:10 to 17:14"
        val RIGHT =
            listOf(
                "Yes. Out on the right, and nobody looked at him.",
                "It does not even brake.",
                "And she never puts it down.",
                "So it was carried over on Tuesday.",
                "All four at once. That is no accident.",
                "So he had a key.",
            )
    }
}
