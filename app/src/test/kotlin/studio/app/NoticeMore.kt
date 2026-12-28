package studio.app

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.inspector.WindowInspector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.script.model.LexKeys

internal fun SlicePlayer.openMore(
    hold: Boolean,
    opening: Int,
    description: String,
    revealed: Boolean = false,
    checkPending: () -> Unit,
): View {
    val existing = WindowInspector.getGlobalWindowViews().toSet()
    val more = words(LexKeys.CHAT_MORE)
    val open = nodes().single { it.visibleAtCheckpoint() && more in it.labels() }.directClick()
    check(open())
    val search = words(LexKeys.CHAT_SEARCH_THREAD)

    fun popup() =
        WindowInspector.getGlobalWindowViews().singleOrNull { view ->
            view !in existing && view.sliceNodes().any { search in it.labels() }
        }
    advanceUntil("notice More") {
        checkPending()
        popup() != null
    }
    val path = if (revealed) "noticeRevealedMore hold=$hold" else "noticeMore hold=$hold opening=$opening"
    val required = if (revealed) listOf(LexKeys.LIVE_REPLY_ACTION) else OPTIONS
    return awaitMenu(MenuOptions(description, required), path, search, ::popup, checkPending)
}

private class MenuOptions(
    val description: String,
    val required: List<String>,
)

private fun SlicePlayer.awaitMenu(
    menu: MenuOptions,
    path: String,
    search: String,
    popup: () -> View?,
    checkPending: () -> Unit,
): View {
    val original = checkNotNull(popup())
    val failures = mutableSetOf<String>()
    for (frame in FIRST..ENTRY_LIMIT) {
        if (frame > FIRST) {
            settle(ONE_FRAME)
            checkPending()
        }
        val current = checkNotNull(popup())
        check(current === original)
        val items = current.sliceNodes()
        val marker = items.single { it.labels().firstOrNull() == search }
        // Probe the panel transform on Search. Neither clipping nor the option size affects this vector.
        val coordinates = marker.layoutInfo.coordinates
        val scale = coordinates.localToRoot(PROBE) - coordinates.localToRoot(Offset.Zero)
        val panel = items.single { SemanticsProperties.VerticalScrollAxisRange in it.config }
        val ready = scale == PROBE && panel.computeEffectiveAlpha() == FULL_ALPHA
        val terminal = ready && frame >= CHECKPOINT
        val sample = "$path frame=$frame ready=$ready span=$scale viewport=${panel.boundsInWindow}"
        val options = traceOptions(items, menu, sample, terminal, failures)
        if (terminal) {
            options.forEach(SemanticsNode::checkSize)
            check(failures.isEmpty()) { "$path entry failures=$failures" }
            return current
        }
    }
    error("$path entry did not finish")
}

private fun SemanticsNode.enabledOption() =
    SemanticsProperties.Disabled !in config && config.getOrNull(SemanticsActions.OnClick)?.action != null

internal fun SemanticsNode.checkLocked() {
    check(lockedOption())
}

private fun SemanticsNode.lockedOption() =
    SemanticsProperties.Disabled in config &&
        SemanticsActions.OnClick !in config &&
        SemanticsActions.OnLongClick !in config &&
        config.getOrNull(SemanticsActions.CustomActions).isNullOrEmpty()

private fun SlicePlayer.traceOptions(
    items: List<SemanticsNode>,
    menu: MenuOptions,
    path: String,
    terminal: Boolean,
    failures: MutableSet<String>,
): List<SemanticsNode> =
    menu.required.map { key ->
        val detail = if (key == LexKeys.CHAT_EARLIER_MESSAGE) words(LexKeys.MEDIA_SHOW_IN_CHAT) else menu.description
        val node = items.option(words(key), detail)
        System.out.appendLine(
            "$path key=$key id=${node.id} enabled=${node.enabledOption()} layout=${node.size} " +
                "window=${node.boundsInWindow} touch=${node.touchBoundsInRoot} first=${node.shortSide()}",
        )
        val disabled = SemanticsProperties.Disabled in node.config
        val click = SemanticsActions.OnClick in node.config
        val visible = node.visibleAtCheckpoint()
        System.out.appendLine(
            "visibility $path key=$key id=${node.id} placed=${node.layoutInfo.isPlaced} " +
                "rootEmpty=${node.boundsInRoot.isEmpty} windowEmpty=${node.boundsInWindow.isEmpty} " +
                "alpha=${node.computeEffectiveAlpha()} visible=$visible disabled=$disabled click=$click",
        )
        if (key == LexKeys.LIVE_REPLY_ACTION && !node.lockedOption()) failures.add("unlockedReply")
        if (node.enabledOption()) {
            if (!visible) failures.add("hidden:$key")
            node.shortSide()?.let { failures.add("$it:$key") }
        } else if (terminal && key != LexKeys.LIVE_REPLY_ACTION) {
            failures.add("inactive:$key")
        }
        node
    }

internal fun List<SemanticsNode>.item(
    label: String,
    detail: String,
): SemanticsNode = option(label, detail).also { it.checkSize() }

private fun List<SemanticsNode>.option(
    label: String,
    detail: String,
): SemanticsNode =
    single { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.map { it.text } == listOf(label, detail)
    }

internal fun noticeKey(hold: Boolean) = if (hold) LexKeys.DECISION_SHOW_OPTIONS else LexKeys.CHAT_PHOTO

internal fun View.reached(result: String) =
    sliceNodes().any {
        it.visibleAtCheckpoint() && result in it.labels() &&
            SemanticsProperties.Disabled !in it.config &&
            it.config.getOrNull(SemanticsActions.OnClick)?.action != null
    }

internal fun SlicePlayer.dismissMore(
    popup: View,
    checkDismissed: () -> Unit,
    checkPending: () -> Unit,
) {
    popup.dismissOutside()
    checkDismissed()
    advanceUntil("dismiss More") {
        checkPending()
        popup !in WindowInspector.getGlobalWindowViews()
    }
    checkDismissed()
    checkPending()
}

internal fun View.dismissOutside() {
    val now = SystemClock.uptimeMillis()
    val outside = MotionEvent.obtain(now, now, MotionEvent.ACTION_OUTSIDE, OUTSIDE, OUTSIDE, NO_META)
    try {
        check(dispatchTouchEvent(outside))
    } finally {
        outside.recycle()
    }
}

internal fun SemanticsNode.checkTarget() {
    check(SemanticsProperties.Disabled !in config)
    checkSize()
}

internal fun SemanticsNode.checkSize() {
    check(visibleAtCheckpoint()) { "Hidden target id=$id" }
    check(generateSequence(this) { it.parent }.none { SemanticsProperties.HideFromAccessibility in it.config }) {
        "Target hidden from accessibility id=$id"
    }
    check(shortSide() == null) { "Undersized target id=$id first=${shortSide()}" }
}

internal fun SemanticsNode.shortSide(): String? =
    when {
        !(boundsInWindow.width >= MIN_TARGET) -> "windowWidth"
        !(boundsInWindow.height >= MIN_TARGET) -> "windowHeight"
        !(touchBoundsInRoot.width >= MIN_TARGET) -> "touchWidth"
        !(touchBoundsInRoot.height >= MIN_TARGET) -> "touchHeight"
        else -> null
    }

internal fun SemanticsNode.directClick(): () -> Boolean {
    checkTarget()
    return checkNotNull(config[SemanticsActions.OnClick].action)
}

internal const val MIN_TARGET = 48f
private const val OUTSIDE = -1f
private const val NO_META = 0
private const val FIRST = 0
private const val CHECKPOINT = 5
private const val ENTRY_LIMIT = 24
private const val FULL_ALPHA = 1f
private const val SPAN = 1024f
private val PROBE = Offset(SPAN, SPAN)
private const val ONE_FRAME = 1
private val OPTIONS =
    listOf(
        LexKeys.LIVE_REPLY_ACTION,
        LexKeys.CHAT_PHOTO,
        LexKeys.DECISION_SHOW_OPTIONS,
        LexKeys.CHAT_EARLIER_MESSAGE,
    )
