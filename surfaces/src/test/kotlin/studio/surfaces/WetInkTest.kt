@file:Suppress("MagicNumber") // The sizes of a small glass and how far a pen has come.

package studio.surfaces

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.RecordInk
import studio.surfaces.statement.InkedLine
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalTextLayoutAudit
import kotlin.test.assertTrue

/** While a sentence runs in, every frame draws it again. Whatever a frame leaves behind has to be swept up while he writes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WetInkTest {
    private val laid = mutableListOf<TextLayoutResult>()
    private lateinit var ink: RecordInk

    @Test
    fun nothingIsAllocatedWhileALineIsWritten() {
        val line = InkedLine(sentence(), ink, density)
        val glass = Glass()
        val left = mutableMapOf<String, Long>()
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, glass, Size(WIDE, HIGH)) {
            val page = Page(this)
            // Half way through its rows, whole, and struck half way: what a frame can meet while he writes.
            for ((run, struck) in listOf(HALF to NONE, WHOLE to NONE, WHOLE to HALF, HALF to HALF)) {
                val pen = Animatable(run)
                val stroke = Animatable(struck)
                val frame = { with(line) { page.drawInk(pen, stroke) } }
                repeat(FRAMES) { frame() }
                val before = allocated()
                repeat(FRAMES) { frame() }
                // Read before the line is named: the words of this list are made of memory too, and the first ones load what builds them.
                val after = allocated()
                left["written $run, struck $struck"] = after - before
            }
            assertTrue(page.lines > 0 && glass.clips > 0, "Nothing was drawn")
        }
        assertTrue(left.values.all { it < FRAMES }, "Bytes left behind in $FRAMES frames: $left")
    }

    /** The longest sentence of the page, in several rows. */
    private fun sentence(): TextLayoutResult {
        spokenScreen({
            ink = RecordInk(Studio.colors)
            hearingDesk {
                CompositionLocalProvider(LocalTextLayoutAudit provides { laid += it }) {
                    smallPhone { laid(struckPage) }
                }
            }
        }) { val _ = nodes() }
        val sentence = laid.maxBy { it.lineCount }
        assertTrue(sentence.lineCount > 1, "One row proves nothing about the next")
        return sentence
    }

    private class Page(
        scope: DrawScope,
    ) : ContentDrawScope,
        DrawScope by scope {
        var lines = 0
            private set

        override fun drawContent() = Unit

        /** What the paint of a test machine costs is not the cost of the page. */
        override fun drawLine(
            color: Color,
            start: Offset,
            end: Offset,
            strokeWidth: Float,
            cap: StrokeCap,
            pathEffect: PathEffect?,
            alpha: Float,
            colorFilter: ColorFilter?,
            blendMode: BlendMode,
        ) {
            lines++
        }
    }

    /** Takes every stroke and keeps nothing, so that what is counted comes from the page. */
    private class Glass(
        ground: Canvas = Canvas(ImageBitmap(1, 1)),
    ) : Canvas by ground {
        var clips = 0
            private set

        override fun save() = Unit

        override fun restore() = Unit

        override fun clipRect(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            clipOp: ClipOp,
        ) {
            clips++
        }
    }

    private companion object {
        val density = Density(1f)
        const val FRAMES = 10_000
        const val WIDE = 344f
        const val HIGH = 200f
        const val HALF = 0.5f
        const val WHOLE = 1f
        const val NONE = 0f

        /** What this thread has taken from the memory so far. The class is not on the class path of Android. */
        fun allocated(): Long {
            val threads =
                Class
                    .forName(
                        "java.lang.management.ManagementFactory",
                    ).getMethod("getThreadMXBean")
                    .invoke(null)
            val count = Class.forName("com.sun.management.ThreadMXBean").getMethod("getCurrentThreadAllocatedBytes")
            return count.invoke(threads) as Long
        }
    }
}
