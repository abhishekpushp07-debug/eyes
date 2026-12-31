package studio.apps.calls

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.MotionEvent
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import studio.ui.testkit.ShotConfig
import java.time.Duration
import kotlin.test.assertTrue

/** A call on a phone whose time the test moves. One pixel is one dp. */
internal fun onPhone(
    content: @Composable () -> Unit,
    play: CallPhone.() -> Unit,
) {
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
        val screen = ComposeView(owner.get())
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Main.immediate + clock)
        val recomposer = Recomposer(scope.coroutineContext)
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        try {
            screen.setParentCompositionContext(recomposer)
            owner.get().setContentView(
                screen,
                LayoutParams(ShotConfig.PhoneTall.widthDp, ShotConfig.PhoneTall.heightDp),
            )
            screen.setContent(content)
            CallPhone(screen, clock) { recomposer.changeCount }.play()
        } finally {
            screen.disposeComposition()
            recomposer.cancel()
            scope.cancel()
        }
    }
}

/** [compositions] counts every pass that changed anything on the screen. */
internal class CallPhone(
    private val screen: ComposeView,
    private val clock: BroadcastFrameClock,
    private val count: () -> Long,
) {
    private var elapsed = START_MS
    val compositions: Long get() = count()

    init {
        advance(SETTLE_MS)
    }

    fun advance(duration: Long) {
        val end = elapsed + duration
        val main = shadowOf(Looper.getMainLooper())
        while (elapsed < end) {
            Snapshot.sendApplyNotifications()
            main.idleFor(Duration.ofMillis(FRAME_MS))
            elapsed += FRAME_MS
            clock.sendFrame(Duration.ofMillis(elapsed).toNanos())
            main.idle()
            layOut()
        }
    }

    fun nodes(): List<SemanticsNode> {
        val root = screen.getChildAt(FIRST) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    fun node(name: String): SemanticsNode = nodes().single { it.press != null && it.words == name }

    /** The latest screen may have lost the control: then there is nothing to push. */
    fun push(name: String) {
        val press = nodes().firstOrNull { it.words == name }?.press ?: return
        assertTrue(press())
        advance(AFTER_MS)
    }

    /** The glass as he sees it. Only native graphics draw it. */
    fun drawn(): Bitmap =
        Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888).also { screen.draw(Canvas(it)) }

    /** One thumb, from one height to another, held for a moment before it lets go. [held]: still down. */
    fun slide(
        fromY: Float,
        toY: Float,
        x: Float = screen.width / HALF,
        toX: Float = x,
        held: () -> Unit = {},
    ) {
        touch(MotionEvent.ACTION_DOWN, x, fromY)
        for (step in FIRST..STEPS) {
            touch(MotionEvent.ACTION_MOVE, x + (toX - x) * step / STEPS, fromY + (toY - fromY) * step / STEPS)
        }
        repeat(STEPS) { touch(MotionEvent.ACTION_MOVE, toX, toY) }
        held()
        touch(MotionEvent.ACTION_UP, toX, toY)
    }

    /** A tap that hits no control. */
    fun tap(y: Float) {
        touch(MotionEvent.ACTION_DOWN, screen.width / HALF, y)
        touch(MotionEvent.ACTION_UP, screen.width / HALF, y)
        advance(AFTER_MS)
    }

    private fun touch(
        action: Int,
        x: Float,
        y: Float,
    ) {
        advance(FRAME_MS)
        val event = MotionEvent.obtain(START_MS, elapsed, action, x, y, FIRST)
        screen.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun layOut() {
        val device = ShotConfig.PhoneTall
        screen.measure(
            MeasureSpec.makeMeasureSpec(device.widthDp, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(device.heightDp, MeasureSpec.EXACTLY),
        )
        screen.layout(FIRST, FIRST, device.widthDp, device.heightDp)
    }

    private companion object {
        const val START_MS = 0L
        const val FRAME_MS = 16L
        const val SETTLE_MS = 48L
        const val AFTER_MS = 640L
        const val FIRST = 0
        const val STEPS = 10
        const val HALF = 2f
    }
}

internal val SemanticsNode.press: (() -> Boolean)? get() = config.getOrNull(SemanticsActions.OnClick)?.action

/** What a reader says instead of the words that stand there. */
internal val SemanticsNode.spoken: String
    get() = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

internal val SemanticsNode.words: String
    get() =
        config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text } +
            spoken

internal val SemanticsNode.layout: TextLayoutResult?
    get() {
        val found = mutableListOf<TextLayoutResult>()
        val told = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(found) == true
        return found.firstOrNull().takeIf { told }
    }
