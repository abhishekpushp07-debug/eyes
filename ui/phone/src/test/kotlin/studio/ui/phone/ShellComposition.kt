package studio.ui.phone

import android.os.Bundle
import android.os.Looper
import android.view.View.MeasureSpec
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
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import java.time.Duration

private const val FRAME_MS = 16L
private const val FRAME_NS = 16_000_000L
private const val START_NS = 0L
private const val DEFAULT_FRAMES = 3

private class ShellClock {
    val clock = BroadcastFrameClock()
    private var time = START_NS

    fun frame() {
        val main = shadowOf(Looper.getMainLooper())
        Snapshot.sendApplyNotifications()
        main.idleFor(Duration.ofMillis(FRAME_MS))
        time += FRAME_NS
        clock.sendFrame(time)
        main.idle()
    }

    /** One task of the main thread and then a frame. False when nothing was waiting. */
    fun step(): Boolean {
        val main = shadowOf(Looper.getMainLooper())
        val waited = !main.isIdle
        if (waited) main.runOneTask()
        Snapshot.sendApplyNotifications()
        time += FRAME_NS
        clock.sendFrame(time)
        return waited
    }
}

internal fun ComposeView.settleShell(frames: Int = DEFAULT_FRAMES) {
    repeat(frames) { (tag as ShellClock).frame() }
}

/** A frame after every single task, so that [look] sees each picture that the phone could show for a moment. */
internal fun ComposeView.stepShell(look: () -> Unit) {
    val host = tag as ShellClock
    var steps = MANY_STEPS
    do {
        val waited = host.step()
        look()
        steps--
    } while (waited && steps > NO_STEPS)
    host.frame()
    look()
}

private const val MANY_STEPS = 500
private const val NO_STEPS = 0
private const val DEFAULT_WIDTH = 412
private const val DEFAULT_HEIGHT = 915
private const val ORIGIN = 0

internal fun withShell(
    content: @Composable () -> Unit,
    check: (ComposeView) -> Unit,
) = withShell(content, restore = null, save = null, check = check)

internal fun withShell(
    content: @Composable () -> Unit,
    restore: Bundle?,
    save: Bundle?,
    check: (ComposeView) -> Unit,
) = withShellActivity(content, restore, save) { _, view -> check(view) }

internal fun withShellActivity(
    content: @Composable () -> Unit,
    restore: Bundle? = null,
    save: Bundle? = null,
    effects: CoroutineDispatcher = Dispatchers.Main.immediate,
    check: (ActivityController<ComponentActivity>, ComposeView) -> Unit,
) {
    val activity = Robolectric.buildActivity(ComponentActivity::class.java)
    val started = if (restore == null) activity.setup() else activity.setup(restore)
    started.use { owner ->
        val host = ShellClock()
        val scope = CoroutineScope(Dispatchers.Main.immediate + host.clock)
        val recomposer = Recomposer(scope.coroutineContext + effects)
        val view = ComposeView(owner.get())
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        try {
            view.tag = host
            view.setParentCompositionContext(recomposer)
            owner.get().setContentView(view)
            view.setContent(content)
            view.settleShell()
            view.resizeShell(DEFAULT_WIDTH, DEFAULT_HEIGHT)
            check(owner, view)
            if (save != null) owner.pause().saveInstanceState(save)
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

internal fun ComposeView.shellNodes(unmerged: Boolean = false): List<SemanticsNode> {
    val owner = getChildAt(ORIGIN) as RootForTest
    owner.measureAndLayoutForTest()
    val nodes = mutableListOf<SemanticsNode>()

    fun visit(node: SemanticsNode) {
        nodes.add(node)
        node.children.forEach(::visit)
    }
    val semantics = owner.semanticsOwner
    visit(if (unmerged) semantics.unmergedRootSemanticsNode else semantics.rootSemanticsNode)
    return nodes
}

/** Words that a node shows or has read out. */
internal fun SemanticsNode.says(words: String): Boolean {
    val spoken = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    val shown = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    return (spoken + shown).any { words in it }
}

/** Not one word of it is cut. */
internal fun SemanticsNode.isWhole(): Boolean {
    val texts = mutableListOf<TextLayoutResult>()
    if (config[SemanticsActions.GetTextLayoutResult].action?.invoke(texts) != true) return false
    return texts.isNotEmpty() && texts.none { it.hasVisualOverflow }
}

internal fun ComposeView.shellText(): List<String> =
    shellNodes().flatMap { node ->
        node.config
            .getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .map { it.text }
    }

/**
 * Every hour, date, charge and count of a picture as text. One pixel in a thousand may differ, so a picture alone does not
 * prove a number.
 */
internal fun figures(content: @Composable () -> Unit): List<String> {
    var found = emptyList<String>()
    withShell(content) { found = it.figures() }
    return found
}

internal fun ComposeView.figures(): List<String> =
    shellNodes().flatMap { node ->
        val count = node.config.getOrNull(SemanticsProperties.StateDescription)
        node.config
            .getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .map { it.text }
            .filter { it.any(Char::isDigit) } + listOfNotNull(count)
    }
