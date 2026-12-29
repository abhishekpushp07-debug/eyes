package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.words.P59Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@Suppress("MagicNumber") // Sizes of the pages it is drawn on.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PairStripTest {
    private val empty = PairStrip<String>()
    private val looks =
        PairLooks<String>(
            Words.of("hi-Latn").text(P59Words.SAME_LETTER),
            { "Tail of the $it" },
            { "It hooks." },
        ) { Laid(turn = -8f) }

    @Test
    fun eitherPageMayComeFirst() {
        for (second in listOf(false, true)) {
            val half = empty.tap("g", second)
            assertEquals(Cut("g", second), half.open)
            assertEquals(emptyList(), half.pairs)
            val whole = half.tap("g", !second)
            assertNull(whole.open)
            assertEquals(listOf("g"), whole.pairs)
        }
    }

    @Test
    fun differentThingsDoNotHoldTogetherAndTheLaterOneGoesBack() {
        val half = empty.tap("g", false)
        assertSame(half, half.tap("t", true))
        assertEquals(Cut("t", false), half.tap("t", false).open, "On its own page the player may change his mind")
    }

    @Test
    fun nothingLiesOnTheStripTwice() {
        val one = empty.tap("g", false)
        assertSame(one, one.tap("g", false))
        val whole = one.tap("g", true)
        assertSame(whole, whole.tap("g", true))
        val more = whole.tap("t", true)
        assertSame(more, more.tap("g", false))
        assertEquals(listOf("t", "g"), more.tap("t", false).pairs, "The latest pair lies in front")
    }

    @Test
    fun oneTapTakesAPairOrTheOpenCutOff() {
        val strip =
            empty
                .tap("g", false)
                .tap("g", true)
                .tap("t", false)
                .tap("t", true)
                .tap("i", true)
        assertEquals(listOf("t"), strip.without("g").pairs)
        assertEquals(strip.open, strip.without("g").open)
        assertNull(strip.without("i").open)
        assertEquals(strip.pairs, strip.without("i").pairs)
        assertEquals(
            Cut("g", false),
            strip
                .without("g")
                .without("i")
                .tap("g", false)
                .open,
        )
    }

    @Test
    fun theStripOnAPhone() {
        val half = empty.tap("g", true)
        val three = listOf("t", "d", "g").fold(empty) { strip, id -> strip.tap(id, true).tap(id, false) }
        shot("empty", font = 1.5f) { strip(empty) }
        shot("half", dark = true) { strip(half) }
        shot("three") { strip(three) }
        for (dark in listOf(false, true)) {
            shot("over", dark, if (dark) 1.5f else 1f) {
                strip(three)
                pairStage("g", looks) { cut, size -> written(cut, size) }
            }
        }
    }

    @Test
    fun everythingOnTheStripIsLargeEnoughForAFinger() {
        val all = listOf("t", "d", "g").fold(empty) { strip, id -> strip.tap(id, true).tap(id, false) }.tap("h", true)
        Shot.matrix("strip-wide", listOf(false), listOf(1.5f), listOf(ShotConfig(640, 160))) {
            table { strip(all) }
        }
    }

    /** At 360 dp the third pair runs over the edge, which says that the strip can be pushed. */
    private fun shot(
        name: String,
        dark: Boolean = false,
        font: Float = 1f,
        content: @Composable BoxScope.() -> Unit,
    ) = Shot.capture("strip-$name", ShotConfig(360, 320, dark, font)) {
        StudioTheme(dark = dark, reduceMotion = true) { table(content) }
    }

    @Composable
    private fun table(content: @Composable BoxScope.() -> Unit) {
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn")) {
            Column(Modifier.fillMaxSize().background(Studio.colors.surface0).padding(12.dp), Arrangement.Bottom) {
                Box(content = content)
            }
        }
    }

    @Composable
    private fun strip(strip: PairStrip<String>) {
        PairStripView(strip, looks, {}) { cut, size -> written(cut, size) }
    }

    /** Two people write the same character. */
    @Composable
    private fun written(
        cut: Cut<String>,
        size: Modifier,
    ) {
        BoxWithConstraints(size.aspectRatio(WIDE).background(Studio.colors.paper), Alignment.Center) {
            val tall = with(LocalDensity.current) { (maxHeight * FONT).toSp() }
            val style = if (cut.second) FontStyle.Italic else FontStyle.Normal
            val weight = if (cut.second) FontWeight.Normal else FontWeight.Bold
            val hand = TextStyle(fontSize = tall, fontWeight = weight, fontStyle = style, fontFamily = FontFamily.Serif)
            Text(cut.id, style = hand, color = Studio.colors.onPaper)
        }
    }

    private companion object {
        const val WIDE = 0.7f
        const val FONT = 0.6f
    }
}
