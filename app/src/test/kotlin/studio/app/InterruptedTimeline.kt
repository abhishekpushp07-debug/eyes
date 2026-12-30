package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import studio.engine.session.SessionState
import studio.script.model.ir.OpContext

private const val FIRST = 0
private const val ONE_FRAME = 1
private const val SCROLL_FRAMES = 48

// A focused chat can persist its position while awaiting a choice as well as a send.
internal fun SlicePlayer.prepareTimeline(declined: (String) -> Unit): InterruptedTimeline? {
    val before = state

    fun skip(reason: String): InterruptedTimeline? {
        declined("input=${before.committedInputs} $reason")
        return null
    }
    val screen = before.director
    val thread = screen.focus as? OpContext.InThread ?: return skip("no chat")
    if (screen.locked || screen.gate != null || before.viewState.openThread != thread.id) return skip("inactive")
    val rows = before.view.items(thread)
    val row = rows.lastOrNull() ?: return skip("empty")
    val timeline = InterruptedTimeline(row.seq, ::nodes) { settle(ONE_FRAME) }
    if (!timeline.readOlder()) return skip("rows=${rows.size} ${timeline.diagnosis}")
    check(state.committedInputs == before.committedInputs && state.director.focus == thread)
    check(state.viewState.openThread == thread.id)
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
    var diagnosis = ""
        private set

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
        val list = checkNotNull(timeline()) { "Expected one mounted chat timeline, $diagnosis" }
        return list.config[SemanticsProperties.VerticalScrollAxisRange].value()
    }

    // Sample once. A declined window must not advance the waiting director or open a notice.
    private fun timeline(): SemanticsNode? {
        val shown = nodes().filter(SemanticsNode::visibleAtCheckpoint)
        if (shown.any { SemanticsProperties.PaneTitle in it.config }) {
            diagnosis = "pane"
            return null
        }
        val vertical = shown.filter { SemanticsProperties.VerticalScrollAxisRange in it.config }
        val reverse = vertical.filter { it.config[SemanticsProperties.VerticalScrollAxisRange].reverseScrolling }
        val keyed = reverse.filter { SemanticsProperties.IndexForKey in it.config }
        val matching = keyed.filter { it.config[SemanticsProperties.IndexForKey](seq.toLong()) >= FIRST }
        val list = matching.singleOrNull()
        val axis = list?.config?.get(SemanticsProperties.VerticalScrollAxisRange)
        val position = if (axis == null) "range=none" else "range=${axis.maxValue()} current=${axis.value()}"
        diagnosis =
            "vertical=${vertical.size} reverse=${reverse.size} keyed=${keyed.size} matching=${matching.size} $position"
        return list?.takeIf { SemanticsActions.ScrollToIndex in it.config && SemanticsActions.ScrollBy in it.config }
    }
}

internal fun InterruptedTimeline?.staysWhere(
    before: SessionState,
    now: SessionState,
) {
    if (this == null) return
    check(before.viewState.scroll == now.viewState.scroll)
    verify()
}
