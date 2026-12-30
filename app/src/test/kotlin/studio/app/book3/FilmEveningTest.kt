package studio.app.book3

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Picture
import android.graphics.SurfaceTexture
import android.os.SystemClock
import android.view.MotionEvent
import android.view.TextureView
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.allViews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.labels
import studio.app.openTool
import studio.app.select
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.testkit.Fixtures
import kotlin.math.abs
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
    fun aFilmOpensOnItsPosterMovesAndTakesTheMoment() = evening { aMoment() }

    @Test
    fun everyQuestionAboutAFilmAndAWallCanBeAnswered() =
        evening {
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

    /** Whatever goes wrong is told together with what the phone showed. */
    private fun evening(play: SlicePlayer.() -> Unit) {
        phoneWithDecoder(bytes = 4_000_000_000)
        SlicePlayer(frames).use { player ->
            runCatching {
                player.open("Four Cameras")
                player.play()
            }.onFailure { throw AssertionError("${it.message}. ${player.shown()}", it) }
        }
    }

    private fun SlicePlayer.shown(): String {
        val now = (host.state.value as? RootState.InTitle)?.session?.state?.value
        val page = nodes().flatMap { it.labels() }.distinct()
        return "Route ${now?.viewState?.route}, question ${now?.interaction?.prompt}, on the page: $page"
    }

    private fun SlicePlayer.open(name: String) {
        wait("the library") { host.startup.value != null && nodes().any { SemanticsActions.OnClick in it.config } }
        select("library", name)
        tap("play", "Play")
        wait("the title") { host.state.value is RootState.InTitle && host.title.value != null }
    }

    /** Every wait of this test has an end that is counted in frames. */
    private fun SlicePlayer.wait(
        what: String,
        done: () -> Boolean,
    ) {
        repeat(FRAMES) {
            if (done()) return
            settle(1)
            Thread.sleep(1)
        }
        error("$what never came")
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

    private fun SlicePlayer.told(): List<String> =
        state.view
            .items(OpContext.InThread(title.cast.threads.single().id))
            .mapNotNull { ((it as? Item.Bubble)?.body as? Body.Text)?.text }

    private fun SlicePlayer.all(words: String): List<SemanticsNode> =
        nodes().filter { node -> node.labels().any { it.startsWith(words) } }

    private fun SlicePlayer.shows(words: String) = all(words).isNotEmpty()

    private fun SlicePlayer.named(words: String): SemanticsNode {
        wait(words) { shows(words) }
        return all(words).first()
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
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val now = SystemClock.uptimeMillis()
            val at = MotionEvent.obtain(down, now, action, box.left + box.width * x, box.top + box.height * y, 0)
            root.dispatchTouchEvent(at)
            at.recycle()
            settle()
        }
    }

    /** Robolectric draws no film, so the window that a phone would make is handed over by hand. */
    private fun SlicePlayer.window() {
        val view = root.allViews.filterIsInstance<TextureView>().single()
        checkNotNull(view.surfaceTextureListener).onSurfaceTextureAvailable(SurfaceTexture(0), view.width, view.height)
    }

    /** This file stands there. A drawn screen weighs megabytes: a few looks are enough, and all of it is given back. */
    private fun SlicePlayer.picture(
        file: String,
        place: () -> Rect,
    ) {
        val path = Fixtures.repoRoot().resolve("titles/_fixtures/p54/assets/img/e1/$file.webp")
        val wanted = BitmapFactory.decodeFile("$path").stamp()
        val away =
            (0 until LOOKS).map {
                settle(FEW)
                val seen = draw(place()).stamp()
                seen.awayFrom(wanted).also { seen.recycle() }.also { if (it < NEAR) return wanted.recycle() }
            }
        error("$file is not what stands there, but this far away: $away")
    }

    private fun SlicePlayer.draw(place: Rect): Bitmap {
        val screen =
            object : Picture() {
                override fun getWidth() = root.width

                override fun getHeight() = root.height

                override fun requiresHardwareAcceleration() = true

                override fun draw(canvas: Canvas) = root.draw(canvas)
            }
        val drawn = Bitmap.createBitmap(screen, root.width, root.height, Bitmap.Config.ARGB_8888)
        val (left, top, wide, high) = listOf(place.left, place.top, place.width, place.height).map(Float::toInt)
        return Bitmap.createBitmap(drawn, left, top, wide, high).also { drawn.recycle() }
    }

    /** As small as a stamp a word on it does not count. Other pictures of this title are 19 away. */
    private fun Bitmap.stamp() = Bitmap.createScaledBitmap(this, STAMP, STAMP, true).also { recycle() }

    /** How far a colour is off, on average. */
    private fun Bitmap.awayFrom(other: Bitmap): Double =
        (0 until width * height)
            .map { getPixel(it % width, it / width) to other.getPixel(it % width, it / width) }
            .flatMap { (here, there) -> COLOURS.map { abs((here shr it and BYTE) - (there shr it and BYTE)) } }
            .average()

    private companion object {
        const val ANSWER = "This is my answer"
        const val STILLS = "This phone shows pictures in place of the film"
        const val NOBODY = "17:10 to 17:14"
        const val STAMP = 12
        const val NEAR = 8.0
        const val LOOKS = 12
        const val FEW = 10
        const val FRAMES = 1_500
        const val BYTE = 255
        val COLOURS = listOf(16, 8, 0)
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
