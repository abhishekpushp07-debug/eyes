package studio.ui.phone.paper

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.PaperSize
import studio.script.model.story.TypeHabits
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.shellNodes
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Line gaps in per cent and the letter sizes of a phone.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TypedCutTest {
    private val long = "The depot closes at six. Every parcel after that waits for the morning desk and for the van."
    private val pages =
        mapOf(
            persistentListOf("The depot closes at six.", "", "Two boxes went to town.") to
                "The depot clos\nTwo boxes went",
            persistentListOf(
                "पिता की चाबी यहाँ है।",
                "दूसरी लाइन यहाँ है।",
            ) to "पिता की चाबी यहाँ है।\nदूसरी लाइन यहाँ है।",
            persistentListOf(long) to "The depot clos\nthat waits for",
        )

    @After
    fun letters() = RuntimeEnvironment.setFontScale(1f)

    /** One row alone says nothing about the gap, however large somebody needs his letters. */
    @Test
    fun theCutOfTheGapShowsBothRowsWhole() {
        for (size in listOf(1f, 1.5f, 2f)) {
            for (leading in listOf(100, 200, 250)) {
                for ((lines, seen) in pages) {
                    val page = TypedPaper(lines, PaperSize(), TypeHabits(leading = leading))
                    val (text, bounds) = drawn(size) { Cut(page, TypeHabits.LEADING) }.single()
                    val told = "$leading per cent at $size: ${text.layoutInput.text}"
                    assertEquals(seen, text.layoutInput.text.text, told)
                    assertFalse(text.didOverflowHeight, told)
                    assertTrue(bounds.height >= text.size.height, "$told, $bounds of ${text.size}")
                }
            }
        }
    }

    @Test
    fun aPageWithoutASecondRowOrSentenceSaysThatNothingCanBeMeasured() {
        val page = TypedPaper(persistentListOf("The gate"), PaperSize(), TypeHabits(leading = 200, afterStop = 2))
        for (trait in listOf(TypeHabits.LEADING, TypeHabits.AFTER_STOP)) {
            val (text) = drawn(1f) { Cut(page, trait) }.single()
            assertEquals("Nothing to measure", text.layoutInput.text.text)
        }
    }

    /** A cut that is lower than its neighbour would tell which machine leaves less room, before anybody has looked at the rows. */
    @Test
    fun twoCutsBesideEachOtherAreEquallyHigh() {
        val (close, wide) =
            listOf(100, 250).map { TypedPaper(persistentListOf(long), PaperSize(), TypeHabits(leading = it)) }
        for (size in listOf(1f, 1.5f, 2f)) {
            fun high(
                page: TypedPaper,
                beside: TypedPaper,
            ) = drawn(size) {
                Cut(page, TypeHabits.LEADING, beside)
                BasicText("Under the cut")
            }.last().second.top
            assertEquals(high(wide, close), high(close, wide), "at $size")
        }
    }

    @Composable
    private fun Cut(
        page: TypedPaper,
        trait: String,
        beside: TypedPaper = page,
    ) = TypedCut(page, trait, Modifier.width(140.dp), beside)

    private fun drawn(
        size: Float,
        content: @Composable () -> Unit,
    ): List<Pair<TextLayoutResult, Rect>> {
        RuntimeEnvironment.setFontScale(size)
        return Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    StudioTheme(dark = false, reduceMotion = true) {
                        Column(Modifier.verticalScroll(rememberScrollState())) { content() }
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(360, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(640, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 360, 640)
            view.shellNodes().mapNotNull { node ->
                val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
                val texts = mutableListOf<TextLayoutResult>()
                if (read?.invoke(texts) == true) texts.first() to node.boundsInRoot else null
            }
        }
    }
}
