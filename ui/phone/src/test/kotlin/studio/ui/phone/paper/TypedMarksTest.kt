package studio.ui.phone.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.PaperSize
import studio.script.model.story.TypeHabits
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.shellNodes
import studio.ui.testkit.ViewFrames
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What is pointed out on a typed page, and how its paragraphs are counted there. */
@Suppress("MagicNumber") // Two short pages and the points of their pictures.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TypedMarksTest {
    private val lines = persistentListOf("The gate is shut.", "", "Paid to ████ at ten.", "", "The key is here.")

    /** An empty line is no paragraph. The eye counts as the ear does, and the two pages can be told by their numbers. */
    @Test
    fun theEyeCountsTheParagraphsThatTheEarHears() {
        val page = TypedPaper(lines, PaperSize(), TypeHabits(numbers = "1)"))
        val seen = drawn(page, null).second
        assertEquals(listOf("1) ", "2) ", "3) "), seen.filter { ")" in it && it.length == 3 })
        val heard = page.spoken("Slip", Words.of("en")).lines().map { it.removePrefix("Slip. ").take(2) }
        assertEquals(listOf("1)", "2)", "3)"), heard)
        assertTrue("Paid to (Covered, letters: 4) at ten." in seen, "$seen")
    }

    /** On the page of the sound machine nobody would look for a letter that the other one spoils. The mark takes him there. */
    @Test
    fun aLetterThatOnlyTheOtherMachineSpoilsIsPointedOutHereToo() {
        val sound = TypedPaper(lines, PaperSize(), TypeHabits())
        for (spoiled in listOf(TypeHabits(sinks = "e"), TypeHabits(worn = "t"))) {
            val trait = if (spoiled.sinks == null) TypeHabits.WORN else TypeHabits.SINKS
            val page = sound.beside(TypedPaper(lines, PaperSize(), spoiled))
            assertTrue(drawn(page, null).first.differs(drawn(page, trait).first) > 100, trait)
            assertEquals(
                0,
                drawn(sound, null).first.differs(drawn(page, null).first),
                "Without a touch nothing gives it away",
            )
        }
    }

    /** A bar tells how many letters it covers. So it is as wide on a page of handwriting or print as on the page of a machine. */
    @Test
    fun aBarIsAsWideAsItsLettersInEveryFace() {
        val faces = listOf(FontFamily.Monospace, FontFamily.Serif, FontFamily.SansSerif, FontFamily.Default)
        val wide =
            faces.map { face ->
                var bar = 0f
                ViewFrames().mount { view ->
                    view.setContent {
                        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                            StudioTheme(dark = false, reduceMotion = true) {
                                TypedLine(
                                    "Paid to ████ at ten.",
                                    MachineText(),
                                    TextStyle(fontSize = 20.sp, fontFamily = face),
                                ) {
                                    bar = it.inkBoxes(TextRange(8, 12)).single().width
                                }
                            }
                        }
                    }
                    view.measure(
                        MeasureSpec.makeMeasureSpec(WIDE, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(WIDE, MeasureSpec.EXACTLY),
                    )
                }
                bar
            }
        assertEquals(List(faces.size) { 48f }, wide.map { it.roundToInt().toFloat() }, "Four letters of twenty points")
    }

    private fun Bitmap.differs(other: Bitmap): Int =
        (0 until height).sumOf { y -> (0 until width).count { getPixel(it, y) != other.getPixel(it, y) } }

    /** The page, and what stands on it in the order of its rows. */
    private fun drawn(
        page: TypedPaper,
        marked: String?,
    ): Pair<Bitmap, List<String>> =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    StudioTheme(dark = false, reduceMotion = true) { TypedSheet(page, Modifier.width(WIDE.dp), marked) }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDE, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(WIDE, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, WIDE, WIDE)
            val words =
                view.shellNodes().mapNotNull { node ->
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.joinToString("") { it.text }
                }
            Bitmap.createBitmap(WIDE, WIDE, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) } to words
        }

    private companion object {
        const val WIDE = 360
    }
}
