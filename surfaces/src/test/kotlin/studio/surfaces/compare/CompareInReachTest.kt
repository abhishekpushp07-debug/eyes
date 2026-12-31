package studio.surfaces.compare

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.surfaces.ArgumentSample
import studio.surfaces.PaperFixture
import studio.surfaces.SpokenScreen
import studio.surfaces.SpokenTarget
import studio.surfaces.ToolSession
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.comparisonFixture
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.SurfaceRequest
import java.io.File

/** The smallest phone and the largest letters: what can be read or touched is on the screen, or a finger brings it. */
@Suppress("MagicNumber") // Whole points, and all of a picture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CompareInReachTest {
    @Test
    fun theAnswerUnderTwoPicturesIsWithinReachOnASmallPhone() =
        everywhere { words, at ->
            ToolSession(::comparisonFixture).use { phone ->
                val plugin = ComparePlugin(phone.session, SpokenTarget()) { remember(it) { ImageBitmap(WIDE, WIDE) } }
                val request = SurfaceRequest(plugin.kind, checkNotNull(phone.state.interaction))
                val cut = mutableListOf<String>()
                small(words, { plugin.Surface(request, SpokenTarget()) }) {
                    custom(words.text(LexKeys.COMPARE_DESCRIBE_LATER))
                    repeat(LIMIT) {
                        custom(words.text(LexKeys.COMPARE_ELSEWHERE))
                        cut += cut("$at, chosen")
                        nodes().last { it.label == words.text(LexKeys.DECISION_CONFIRM) }.activate()
                        cut += cut("$at, missed")
                    }
                    save("overlay $at")
                }
                cut
            }
        }

    @Test
    fun theAnswerOverTwoPagesIsWithinReachOnASmallPhone() =
        everywhere { words, at ->
            PaperFixture(filled = true).use { papers ->
                val cut = mutableListOf<String>()
                small(words, { comparisonPicker(papers.selection, ArgumentSample.CHOOSE, { null }) {} }) {
                    cut += cut("$at, closed")
                    nodes().single { it.label == words.text(LexKeys.COMPARE_DETAILS) }.activate()
                    cut += cut("$at, details")
                    // Two pages and their details, and none of the three is squeezed out by the others.
                    val parts = nodes().filter { SemanticsActions.ScrollBy in it.config }.map { it.size.height }
                    if (parts.size != 3 || parts.min() < TOUCH) cut += "$at, details: $parts high"
                    save("pick $at")
                }
                cut
            }
        }

    private fun everywhere(cut: (Lexicon, String) -> List<String>) {
        val all =
            listOf("en", "hi", "hi-Latn").flatMap { tag ->
                listOf(PLAIN, LARGEST).flatMap { letters ->
                    RuntimeEnvironment.setFontScale(letters)
                    try {
                        cut(Words.of(tag), "$tag $letters")
                    } finally {
                        RuntimeEnvironment.setFontScale(PLAIN)
                    }
                }
            }
        assertEquals("", all.joinToString("\n"))
    }

    private fun small(
        words: Lexicon,
        tool: @Composable () -> Unit,
        look: SpokenScreen.() -> Unit,
    ) = spokenScreen({
        CompositionLocalProvider(LocalStudioLexicon provides words) {
            Box(Modifier.wrapContentSize(Alignment.TopStart).size(WIDE.dp, HIGH.dp)) { tool() }
        }
    }, look)

    private fun SpokenScreen.cut(at: String): List<String> =
        nodes().filterNot { it.whole() && it.written() }.map { "$at: ${it.said()} ${it.sight()} of ${it.size}" }

    /** All of it is on the screen, or a finger can bring the rest. */
    private fun SemanticsNode.whole(): Boolean {
        val scrolled = generateSequence(parent) { it.parent }.any { SemanticsActions.ScrollBy in it.config }
        if (said().isBlank() || scrolled) return true
        val least = if (clickable) TOUCH else NONE
        val seen = sight()
        return seen.width >= maxOf(size.width - 1f, least) && seen.height >= maxOf(size.height - 1f, least)
    }

    /** A text that got too little room is cut within its own bounds. */
    private fun SemanticsNode.written(): Boolean {
        val lines = mutableListOf<TextLayoutResult>()
        val told = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(lines)
        return told != true || lines.none { it.didOverflowHeight }
    }

    private fun SemanticsNode.sight() =
        boundsInRoot.intersect(Rect(Offset.Zero, Offset(WIDE.toFloat(), HIGH.toFloat())))

    private fun SemanticsNode.said() = label.ifBlank { description }

    private fun SpokenScreen.save(at: String) {
        val seen = Bitmap.createBitmap(drawn(), 0, 0, WIDE, HIGH)
        File("build/reach").also(File::mkdirs).resolve("$at.png").outputStream().use {
            seen.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private companion object {
        /** What a phone of 360 x 640 has left under its clock and over three navigation buttons. */
        const val WIDE = 360
        const val HIGH = 568
        const val PLAIN = 1f
        const val LARGEST = 2f
        const val TOUCH = 48f
        const val NONE = 0f
        const val LIMIT = 3
    }
}
