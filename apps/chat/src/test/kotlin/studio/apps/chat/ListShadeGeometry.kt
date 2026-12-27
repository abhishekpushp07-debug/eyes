package studio.apps.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val FIRST_ROW = 0
private const val SINGLE_PIXEL = 1f
private const val NO_HORIZONTAL_SHIFT = 0f
private const val SECOND_DESK = 1
private const val DISMISS_FRAMES = 36
private const val UNREAD_AFTER_RESTORE = 6

internal data class DeskAnchor(
    val label: String?,
    val row: Rect,
    val viewport: Rect,
) {
    fun below(height: Float) =
        copy(row = row.translate(NO_HORIZONTAL_SHIFT, height), viewport = viewport.copy(top = viewport.top + height))
}

internal fun ComposeView.listRows() =
    chatNodes()
        .filter {
            it.config.contains(SemanticsActions.OnLongClick) && !it.boundsInRoot.isEmpty && it.chatLabel() != null
        }.sortedBy { it.boundsInRoot.top }

internal fun ComposeView.listAnchor(): DeskAnchor {
    val row = listRows().filter { it.chatLabel()?.startsWith("Desk ") == true }[SECOND_DESK]
    val list = chatNodes().single { it.config.contains(SemanticsActions.ScrollToIndex) }
    return DeskAnchor(row.chatLabel(), row.boundsInRoot, list.boundsInRoot)
}

internal fun ComposeView.checkNotice(before: DeskAnchor): Rect {
    val notice = chatNodes().single { it.layoutInfo.isPlaced && SemanticsProperties.LiveRegion in it.config }
    assertTrue(notice.chatLabel()?.startsWith("Dispatch,") == true)
    val bounds = notice.boundsInRoot
    assertTrue(!bounds.isEmpty)
    assertEquals(before.viewport.top, bounds.top)
    assertEquals(before.below(bounds.height), listAnchor())
    return bounds
}

internal fun ComposeView.dismissFirstNotice(before: DeskAnchor) {
    val first = checkNotice(before)
    val swipe = TimelineFinger(this, first.center)
    swipe.moveBy(-first.height)
    swipe.lift()
    settleChat(DISMISS_FRAMES)
    assertTrue(chatNodes().none { it.layoutInfo.isPlaced && SemanticsProperties.LiveRegion in it.config })
    assertEquals(before, listAnchor())
}

internal fun ComposeView.checkTurn(before: DeskAnchor) {
    val turns = chatNodes().filter { it.layoutInfo.isPlaced && it.chatLabel() == "Your turn, Dispatch" }
    if (turns.isEmpty()) return assertEquals(before, listAnchor())
    val turn = turns.single()
    assertTrue(!turn.boundsInRoot.isEmpty)
    val strip = assertNotNull(turn.layoutInfo.parentInfo)
    assertTrue(strip.isPlaced && strip.height >= turn.size.height)
    assertEquals(before.below(strip.height.toFloat()), listAnchor())
}

internal data class ReadingPlace(
    val tenth: Float,
    val thirteenth: Float,
)

// The keyboard can change height on restart. Compare both rows to the dock.
internal fun ComposeView.readingPlace(): ReadingPlace {
    val dock = timelineNode().boundsInRoot.bottom
    val rows = listRows()

    fun gap(label: String): Float {
        val row = rows.single { it.chatLabel()?.startsWith(label) == true }
        return dock - row.boundsInRoot.top
    }

    return ReadingPlace(gap("Dispatch note 10."), gap("Dispatch note 13."))
}

internal fun ComposeView.checkRestoredReadingPlace(
    saved: ReadingPlace,
    words: Lexicon,
) {
    // The restored read mark inserts a divider above note 13, leaving its clipped edge fixed.
    val line = timelineText(ChatStrings(words).divider(UNREAD_AFTER_RESTORE))
    val divider = assertNotNull(line.layoutInfo.parentInfo).height
    assertTrue(divider >= line.size.height)
    val prior = messageNode("Dispatch note 12.").boundsInRoot
    val next = messageNode("Dispatch note 13.").boundsInRoot
    assertTrue(line.boundsInRoot.top >= prior.bottom && line.boundsInRoot.bottom <= next.top)
    assertEquals(saved.copy(tenth = saved.tenth + divider), readingPlace())
}

/** Cross the top by one pixel and reverse before the list can recycle the cached row. */
internal fun ComposeView.checkRowReentry(
    scroll: LazyListState,
    thread: ThreadId,
) {
    val row = listRows().first()
    val tap = assertNotNull(row.config[SemanticsActions.OnClick].action)
    val hold = assertNotNull(row.config[SemanticsActions.OnLongClick].action)
    val height = row.boundsInRoot.height
    val finger = TimelineFinger(this, listRows().last().boundsInRoot.center)
    finger.moveBy(-height)
    val remaining = listRows().first().boundsInRoot.height
    assertEquals(thread.value, scroll.layoutInfo.visibleItemsInfo[FIRST_ROW].key)
    finger.moveBy(-remaining - SINGLE_PIXEL)
    assertTrue(scroll.layoutInfo.visibleItemsInfo.none { it.key == thread.value })
    finger.moveBy(height + SINGLE_PIXEL)
    assertEquals(thread.value, scroll.layoutInfo.visibleItemsInfo[FIRST_ROW].key)
    assertFalse(tap())
    assertFalse(hold())
    finger.lift()
    layoutChat()
    assertEquals(thread.value, scroll.layoutInfo.visibleItemsInfo[FIRST_ROW].key)
    assertFalse(tap())
    assertFalse(hold())
}
