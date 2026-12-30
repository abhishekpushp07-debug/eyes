package studio.ui.settings.panel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View.MeasureSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals

/** A ring with a gap turns, for whoever has ever waited for anything. No picture test sees so few pixels. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-xxhdpi")
@Suppress("MagicNumber") // Counts pixels.
internal class RingTest {
    @Test
    fun whatIsNotTickedIsAWholeEmptyRing() {
        for (given in listOf(false, true)) {
            val seen = look(left = 0) { yesRow("Count me in", given) {} }
            assertEquals(Seen(whole = true, held = given), seen, "ticked: $given")
        }
    }

    /** Three small rings say how far it still is. The one that is still to come does not look as if it was loading. */
    @Test
    fun theQuestionStillToComeIsAWholeEmptyRing() {
        val state =
            AfterState(AfterQuestion.entries, { _, _ -> }) { _, _ -> }.apply { choose(AfterAnswer.YES) }
        val seen = List(3) { FIRST + it * STEP }.map { left -> look(left) { AfterEpisode(state) } }
        assertEquals(listOf(true, false, false).map { Seen(whole = true, held = it) }, seen)
    }

    private data class Seen(
        val whole: Boolean,
        val held: Boolean,
    )

    /** Looks at the first thing that is drawn in the 24 dp that begin at [left]. */
    private fun look(
        left: Int,
        content: @Composable () -> Unit,
    ): Seen {
        lateinit var picture: Bitmap
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                StudioTheme { CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), content) }
            }
            frames.advance(A_MOMENT)
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDE * PIXELS, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HIGH * PIXELS, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, WIDE * PIXELS, HIGH * PIXELS)
            picture = Bitmap.createBitmap(WIDE * PIXELS, HIGH * PIXELS, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
        }
        val ground = picture.getPixel(0, 0)

        fun ink(
            x: Int,
            y: Int,
        ) = picture.getPixel(x, y) != ground
        val columns = left * PIXELS until (left + BOX) * PIXELS
        val rows =
            (0 until HIGH * PIXELS)
                .dropWhile { y -> columns.none { ink(it, y) } }
                .takeWhile { y -> columns.any { ink(it, y) } }
        val across = columns.filter { x -> rows.any { ink(x, it) } }
        val x = (across.first() + across.last()) / 2.0
        val y = (rows.first() + rows.last()) / 2.0
        val radius = (across.last() - across.first()) / 2.0 - PIXELS / 2.0
        val around =
            (0 until TURN step STEP_OF_TURN).map { Math.toRadians(it.toDouble()) }.map {
                ink((x + radius * cos(it)).toInt(), (y + radius * sin(it)).toInt())
            }
        return Seen(whole = around.all { it }, held = ink(x.toInt(), y.toInt()))
    }

    private companion object {
        const val PIXELS = 3
        const val WIDE = 360
        const val HIGH = 640
        const val BOX = 24
        const val FIRST = 24
        const val STEP = BOX + 4
        const val TURN = 360
        const val STEP_OF_TURN = 15
        const val A_MOMENT = 100L
    }
}
