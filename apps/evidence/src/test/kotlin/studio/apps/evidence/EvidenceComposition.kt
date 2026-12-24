package studio.apps.evidence

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

private const val FRAME_MS = 16L
private const val NANOS_PER_MS = 1_000_000L
private const val START_NS = 0L
private const val DEFAULT_FRAMES = 3
private const val SAME_INSTANT_MS = 0L

private class ShellClock {
    val clock = BroadcastFrameClock()
    private var time = START_NS

    fun frame(elapsedMs: Long = FRAME_MS) {
        val main = shadowOf(Looper.getMainLooper())
        Snapshot.sendApplyNotifications()
        main.idleFor(Duration.ofMillis(elapsedMs))
        time += elapsedMs * NANOS_PER_MS
        clock.sendFrame(time)
        main.idle()
    }
}

/** Flush composition at the same instant after a grant, without adding another display interval. */
internal fun ComposeView.advanceShell(elapsedMs: Long) {
    val clock = tag as ShellClock
    clock.frame(elapsedMs)
    repeat(DEFAULT_FRAMES) { clock.frame(SAME_INSTANT_MS) }
}

internal fun ComposeView.settleShell(frames: Int = DEFAULT_FRAMES) {
    repeat(frames) { (tag as ShellClock).frame() }
}

private const val DEFAULT_WIDTH = 412
private const val DEFAULT_HEIGHT = 915
private const val ORIGIN = 0

internal fun withShell(
    content: @Composable () -> Unit,
    check: (ComposeView) -> Unit,
) {
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
        val host = ShellClock()
        val scope = CoroutineScope(Dispatchers.Main.immediate + host.clock)
        val recomposer = Recomposer(scope.coroutineContext)
        val view = ComposeView(owner.get())
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        try {
            view.tag = host
            view.setParentCompositionContext(recomposer)
            owner.get().setContentView(view)
            view.setContent(content)
            view.settleShell()
            view.resizeShell(DEFAULT_WIDTH, DEFAULT_HEIGHT)
            check(view)
        } finally {
            view.disposeComposition()
            recomposer.cancel()
            scope.cancel()
        }
    }
}

internal fun ComposeView.resizeShell(
    w: Int,
    h: Int,
) {
    // The activity can remeasure MATCH_PARENT during the next frame. Keep the requested
    // dimensions on the child so the following draw and semantics use the same viewport.
    layoutParams =
        layoutParams.apply {
            width = w
            height = h
        }
    requestLayout()
    measure(
        MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY),
    )
    layout(ORIGIN, ORIGIN, w, h)
    settleShell()
    check(width == w && height == h) { "Requested ${w}x$h but laid out ${width}x$height" }
}

internal fun ComposeView.shellNodes(): List<SemanticsNode> {
    val owner = getChildAt(ORIGIN) as RootForTest
    owner.measureAndLayoutForTest()
    val nodes = mutableListOf<SemanticsNode>()

    fun visit(node: SemanticsNode) {
        nodes.add(node)
        node.children.forEach(::visit)
    }
    visit(owner.semanticsOwner.rootSemanticsNode)
    return nodes
}
