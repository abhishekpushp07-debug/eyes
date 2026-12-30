package studio.apps.social

import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.input.key.KeyEvent as KeyPress

private const val WIDTH = 360
private const val HEIGHT = 640
private const val FRAME_MS = 16L
private const val NANOS = 1_000_000L
private const val ORIGIN = 0
private const val START = 0L
private const val HALF = 2f
private const val NO_META = 0

/** One screen in virtual time. The test asks for what is read out and lets the clock run. */
internal class SocialHost(
    val view: ComposeView,
    private val clock: BroadcastFrameClock,
) {
    private var time = START

    /** As tall as the phone that the test names, or as an ordinary one. */
    private val tall = view.resources.configuration.run { if (screenWidthDp == WIDTH) screenHeightDp else HEIGHT }

    fun nodes(merged: Boolean = true): List<SemanticsNode> =
        checkNotNull(view.composeRoot()).semanticsOwner.getAllSemanticsNodes(mergingEnabled = merged)

    /** One finger in the middle of the screen. */
    fun touch(action: Int) {
        val event = MotionEvent.obtain(time, time, action, WIDTH / HALF, tall / HALF, NO_META)
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    /** The phone's own way back, a gesture or a key. */
    fun back() = (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()

    /** Down and up again, as a keyboard sends it. */
    fun key(code: Int) {
        val root = checkNotNull(view.composeRoot())
        val presses = listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)
        presses.forEach { root.sendKeyEvent(KeyPress(KeyEvent(it, code))) }
    }

    fun advance(durationMs: Long) {
        val end = time + durationMs
        while (time < end) {
            time += FRAME_MS
            frame()
        }
    }

    private fun frame() {
        val main = shadowOf(Looper.getMainLooper())
        Snapshot.sendApplyNotifications()
        main.idle()
        clock.sendFrame(time * NANOS)
        Snapshot.sendApplyNotifications()
        main.idle()
        view.measure(exactly(WIDTH), exactly(tall))
        view.layout(ORIGIN, ORIGIN, WIDTH, tall)
    }

    private fun View.composeRoot(): RootForTest? =
        when (this) {
            is RootForTest -> this
            is ViewGroup -> (ORIGIN until childCount).firstNotNullOfOrNull { getChildAt(it).composeRoot() }
            else -> null
        }

    private fun exactly(size: Int) = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
}

internal fun onScreen(
    content: @Composable () -> Unit,
    block: SocialHost.() -> Unit,
) {
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Main.immediate + clock)
        val recomposer = Recomposer(scope.coroutineContext)
        val view = ComposeView(activity.get())
        view.setParentCompositionContext(recomposer)
        activity.get().setContentView(view)
        scope.launch(start = CoroutineStart.UNDISPATCHED) { recomposer.runRecomposeAndApplyChanges() }
        try {
            view.setContent(content)
            SocialHost(view, clock).block()
        } finally {
            view.disposeComposition()
            recomposer.cancel()
            scope.cancel()
        }
    }
}
