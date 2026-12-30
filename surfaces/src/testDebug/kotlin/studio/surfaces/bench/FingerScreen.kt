package studio.surfaces.bench

import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.AudioManager
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import org.robolectric.RuntimeEnvironment
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames

/** One finger on a screen in virtual time. The desk has a class with the same calls. */
internal fun fingerScreen(
    content: @Composable () -> Unit,
    play: FingerScreen.() -> Unit,
) {
    val frames = ViewFrames()
    frames.mount { view ->
        view.setContent { benchWords { StudioTheme(dark = true, content = content) } }
        FingerScreen(view, frames).apply { pause(FRAME) }.play()
    }
}

internal class FingerScreen(
    private val view: ComposeView,
    private val frames: ViewFrames,
) {
    private var since = START

    fun down(
        x: Float,
        y: Float,
    ) {
        since = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, x, y)
    }

    fun to(
        x: Float,
        y: Float,
    ) = touch(MotionEvent.ACTION_MOVE, x, y)

    fun up(
        x: Float,
        y: Float,
    ) = touch(MotionEvent.ACTION_UP, x, y)

    fun pause(ms: Long) {
        frames.advance(ms)
        (view.getChildAt(FIRST) as RootForTest).measureAndLayoutForTest()
    }

    /** How bright the glass is there. */
    fun light(
        x: Float,
        y: Float,
    ): Float {
        val glass = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(glass))
        return Color(glass.getPixel(x.toInt(), y.toInt())).luminance()
    }

    private fun touch(
        type: Int,
        x: Float,
        y: Float,
    ) {
        val event = MotionEvent.obtain(since, SystemClock.uptimeMillis(), type, x, y, FIRST)
        try {
            view.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        pause(FRAME)
    }
}

/** A window waits for a clock that all tests share. After another test it stands still, and no picture would be read. */
@OptIn(InternalComposeUiApi::class)
internal fun onOwnClock(play: () -> Unit) {
    val own =
        WindowRecomposerFactory { root ->
            val owner = checkNotNull(root.findViewTreeLifecycleOwner())
            val context = owner.lifecycleScope.coroutineContext.minusKey(Job)
            root.createLifecycleAwareWindowRecomposer(context + BroadcastFrameClock())
        }
    WindowRecomposerPolicy.withFactory(own, play)
}

/** A phone of the tests is born mute, and then a bench shows its words by itself. */
internal fun loudPhone() =
    RuntimeEnvironment
        .getApplication()
        .getSystemService(AudioManager::class.java)
        .setStreamVolume(AudioManager.STREAM_MUSIC, LOUD, FIRST)

private const val LOUD = 5
private const val FRAME = 16L
