package studio.apps.photos.view

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.photos.Open
import studio.apps.photos.PaintedPictures
import studio.apps.photos.Seat
import studio.apps.photos.clip
import studio.apps.photos.gallery
import studio.apps.photos.photosScreen
import studio.apps.photos.picture
import studio.script.model.Words
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import studio.script.model.story.Photo
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** He reads what is said in a film to its end and turns to the next one. What is said there begins at its beginning (decision 151). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
@Suppress("MagicNumber") // Places on the glass, days and frames of films.
internal class ClipWordsTest {
    private val frames = ViewFrames()
    private val seat = Seat()

    private object Life : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    @Test
    fun `the words of the next film begin at their beginning`() =
        frames.mount { view ->
            val films =
                listOf(
                    "a",
                    "b",
                ).map { picture(it, 9, Photo.Kind.CLIP, clip = clip(it, 12, said(it), null, emptyList())) }
            view.setContent {
                StudioTheme(reduceMotion = true) {
                    CompositionLocalProvider(
                        LocalStudioLexicon provides Words.of("en"),
                        LocalLifecycleOwner provides Life,
                    ) {
                        photosScreen(gallery(films), seat, PaintedPictures, StoryLinks())
                    }
                }
            }
            seat.move { it.look(Open("a")) }
            frames.advance(400)
            assertEquals(0f, view.read("a").value())
            assertEquals(
                true,
                view
                    .words("a")
                    .config[SemanticsActions.ScrollBy]
                    .action
                    ?.invoke(0f, 900f),
            )
            frames.advance(900)
            assertTrue(view.read("a").run { value() > 0f && value() == maxValue() }, "He read to the end")
            view.turn()
            assertEquals(Open("b"), seat.visit.open)
            assertEquals(0f, view.read("b").value())
        }

    /** More than there is room for under a film. */
    private fun said(film: String) = FilmWords(heard = List(12) { HeardLine(it, it + 1, "Line $it of $film", "Guard") })

    private fun ComposeView.turn() {
        val hand = ViewHand(this)
        hand.down(Offset(300f, 200f))
        hand.moves(Offset(60f, 204f))
        hand.up()
        frames.advance(1_200)
    }

    private fun ComposeView.read(film: String) = words(film).config[SemanticsProperties.VerticalScrollAxisRange]

    /** The place that holds the words of that film. */
    private fun ComposeView.words(film: String): SemanticsNode {
        val root = getChildAt(0) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).single { node ->
            node.children.any { row -> row.text().any { "Line 0 of $film" in it.text } }
        }
    }

    private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text).orEmpty()
}
