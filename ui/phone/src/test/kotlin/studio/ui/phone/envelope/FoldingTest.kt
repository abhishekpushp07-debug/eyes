package studio.ui.phone.envelope

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.settleShell
import studio.ui.phone.withShell
import kotlin.test.assertEquals

/** His sentence is put away over the foot of the conversation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FoldingTest {
    private var gone = NONE

    private fun folding(
        still: Boolean = false,
        check: ComposeView.() -> Unit,
    ) = withShell({
        StudioTheme(dark = false, reduceMotion = still) {
            Box(Modifier.fillMaxSize(), Alignment.BottomCenter) { Folding("Day 4", "It was Tarn.") { gone++ } }
        }
    }) { it.check() }

    @Test
    fun itStandsLongEnoughToReadTheDayAndThenItIsGone() =
        folding {
            settleShell(STAMPED)
            assertEquals(NONE, gone)
            settleShell(STAMPED)
            assertEquals(ONE, gone)
        }

    @Test
    fun aTapEndsIt() =
        folding {
            val down = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val now = SystemClock.uptimeMillis()
                val event = MotionEvent.obtain(down, now, action, width / HALF, height - LOW, NONE)
                dispatchTouchEvent(event)
                event.recycle()
                settleShell(ONE)
            }
            assertEquals(ONE, gone)
        }

    /** Between 200 and 400 milliseconds the folded sheet lies still. */
    @Test
    fun withReducedMotionNothingGlides() {
        for (still in listOf(true, false)) {
            folding(still) {
                settleShell(FOLDED)
                val before = drawn()
                settleShell(LATER)
                assertEquals(still, before.sameAs(drawn()), "reduced: $still")
            }
        }
    }

    private fun ComposeView.drawn() =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val HALF = 2f

        /** The envelope stands above the place where he writes. */
        const val LOW = 130f

        /** Frames of 16 milliseconds, after the few that the screen needs to come up. */
        const val STAMPED = 60
        const val FOLDED = 9
        const val LATER = 5
    }
}
