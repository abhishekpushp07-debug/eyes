package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.script.model.ir.OpContext

private const val FIRST = 0
private const val ONE_FRAME = 1
private const val SCROLL_FRAMES = 48

// A focused chat can persist its position while awaiting a choice as well as a send.
internal fun SlicePlayer.prepareTimeline(declined: (String) -> Unit): InterruptedTimeline? {
    fun skip(reason: String): InterruptedTimeline? {
        declined(reason)
        return null
    }
    val screen = state.director
    val thread = screen.focus as? OpContext.InThread ?: return skip("no chat")
    if (screen.locked || screen.gate != null || state.viewState.openThread != thread.id) return skip("inactive")
    if (nodes().any { SemanticsProperties.PaneTitle in it.config && !it.boundsInWindow.isEmpty }) return skip("pane")
    val row = state.view.items(thread).lastOrNull() ?: return skip("empty")
    val timeline = InterruptedTimeline(row.seq, ::nodes) { settle(ONE_FRAME) }
    if (!timeline.readOlder()) return skip("no scrollable timeline")
    checkNotNull(state.viewState.scroll[thread.id]) { "Missing settled chat anchor at input ${state.committedInputs}" }
    return timeline
}

// Look up the mounted list again after recreation. Never hold a node or its scroll action across windows.
internal class InterruptedTimeline(
    private val seq: Int,
    private val nodes: () -> List<SemanticsNode>,
    private val step: () -> Unit,
) {
    private var held = NO_SHIFT

    fun readOlder(): Boolean {
        val list = timeline() ?: return false
        val range = list.config[SemanticsProperties.VerticalScrollAxisRange]
        if (range.maxValue() <= NO_SHIFT) return false
        // Re-entering from an unread divider may already leave the list at its oldest edge.
        if (range.value() > NO_SHIFT) {
            check(list.config[SemanticsActions.ScrollToIndex].action?.invoke(FIRST) == true)
            repeat(SCROLL_FRAMES) { step() }
            check(offset() == NO_SHIFT) { "Could not reach the newest chat row" }
        }
        scroll(LIST_STEP)
        held = offset()
        check(held > NO_SHIFT) { "Chat did not move into history" }
        return true
    }

    fun verify() {
        val restored = offset()
        check(held > NO_SHIFT && restored == held) { "Chat offset changed from $held to $restored" }
    }

    fun latest() {
        scroll(-LIST_STEP)
        check(offset() == NO_SHIFT) { "Chat did not return to the newest row" }
    }

    private fun scroll(delta: Float) {
        val action = checkNotNull(timeline()).config[SemanticsActions.ScrollBy].action
        check(action?.invoke(NO_SHIFT, delta) == true) { "Chat rejected scrolling" }
        repeat(SCROLL_FRAMES) { step() }
    }

    private fun offset(): Float {
        val list = checkNotNull(timeline()) { "Expected one mounted chat timeline" }
        return list.config[SemanticsProperties.VerticalScrollAxisRange].value()
    }

    private fun timeline(): SemanticsNode? =
        nodes().singleOrNull { node ->
            val axis = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
            val key = node.config.getOrNull(SemanticsProperties.IndexForKey)
            !node.boundsInWindow.isEmpty && node.computeEffectiveAlpha() > NO_SHIFT &&
                axis?.reverseScrolling == true && SemanticsActions.ScrollToIndex in node.config &&
                key != null && key(seq.toLong()) >= FIRST
        }
}
