package studio.apps.photos.view

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.photos.Open
import studio.apps.photos.PaintedPictures
import studio.apps.photos.Seat
import studio.apps.photos.frame
import studio.apps.photos.gallery
import studio.apps.photos.photosScreen
import studio.apps.photos.picture
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.story.PictureFacts.Field
import studio.script.model.words.P58Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.media.SheetAnswers
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The details of a picture on the smallest glass in letters of twice their size, with one finger and nothing else. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
@Suppress("MagicNumber") // Places on the glass and moments in milliseconds.
internal class SmallSheetTest {
    private val frames = ViewFrames()

    /** The row that asks once more stands below the lines, and here below the edge of the glass. Nothing would say so. */
    @Test
    fun `whoever presses a line has the button that confirms it on the glass`() {
        for (language in listOf("en", "hi", "hi-Latn")) {
            for ((label, field) in listOf(P58Words.MADE to Field.MADE, P58Words.EDITED to Field.EDITED)) {
                val words = Words.of(language)
                val told = mutableListOf<Field>()
                sheet(words, SheetAnswers(answer = told::add)) {
                    tap(words.text(P58Words.DETAILS))
                    reach(words.text(label))
                    tap(words.text(label))
                    val confirm = words.text(LexKeys.DECISION_CONFIRM)
                    assertEquals(0, reach(confirm), "$language $field: so often he had to pull")
                    tap(confirm)
                    assertEquals(listOf(field), told, language)
                }
            }
        }
    }

    /** How often he has to pull the sheet up before all of [label] lies on the glass. */
    private fun ComposeView.reach(label: String): Int {
        repeat(6) { pulls ->
            val at = button(label)
            if (at != null && at.boundsInRoot.height == at.size.height.toFloat() &&
                at.boundsInRoot.bottom <= height
            ) {
                return pulls
            }
            ViewHand(this).run {
                down(Offset(180f, 500f))
                moves(Offset(180f, 250f))
                up()
            }
            frames.advance(900)
        }
        throw AssertionError("\"$label\" stays below the edge: ${button(label)?.boundsInRoot}")
    }

    private fun ComposeView.tap(label: String) {
        val place = checkNotNull(button(label)) { "No $label" }.boundsInRoot
        assertTrue(place.bottom <= height, "$label lies at $place")
        ViewHand(this).tap(place.center)
        frames.advance(900)
    }

    private fun ComposeView.button(label: String): SemanticsNode? =
        (getChildAt(0) as RootForTest)
            .also { it.measureAndLayoutForTest() }
            .semanticsOwner
            .getAllSemanticsNodes(mergingEnabled = true)
            .filter { SemanticsActions.OnClick in it.config }
            .firstOrNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true }

    private fun sheet(
        words: Lexicon,
        answers: SheetAnswers,
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        val seat = Seat()
        val facts =
            picture("a", 9)
                .held.cover.facts
                .copy(device = "Rear camera", place = "Gate 2", edited = false)
        val lying =
            picture(
                "a",
                9,
            ).run { copy(held = held.copy(frames = persistentListOf(frame("a", 9).copy(facts = facts)))) }
        view.setContent {
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides words, LocalDensity provides Density(1f, 2f)) {
                    photosScreen(gallery(listOf(lying)), seat, PaintedPictures, StoryLinks(sheet = { answers }))
                }
            }
        }
        frames.advance(64)
        seat.move { it.look(Open("a")) }
        frames.advance(900)
        view.play()
    }
}
