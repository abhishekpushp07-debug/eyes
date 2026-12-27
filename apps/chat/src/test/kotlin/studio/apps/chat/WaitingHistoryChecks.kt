package studio.apps.chat

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import studio.engine.session.SessionState
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TRANSPARENT = 0f
private const val NOW = 0L

internal fun ComposeView.clippedReply(
    reply: String,
    top: Float,
) = mediaNodes(true).single { node ->
    val actions = node.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
    node.layoutInfo.isPlaced && node.computeEffectiveAlpha() > TRANSPARENT &&
        node.boundsInRoot.top == top && actions.any { it.label == reply }
}

internal fun MediaSession.checkHistoryUnchanged(before: SessionState) {
    advance(NOW)
    val after = director.state.value
    assertEquals(before.playback, after.playback)
    assertEquals(before.view.revealed, after.view.revealed)
    assertEquals(before.viewState.route, after.viewState.route)
    assertEquals(before.viewState.openThread, after.viewState.openThread)
    assertEquals(before.director.mode, after.director.mode)
    assertEquals(before.director.focus, after.director.focus)
    assertEquals(before.director.notices, after.director.notices)
    assertEquals(before.readThrough, after.readThrough)
    assertEquals(before.viewState.readThrough, after.viewState.readThrough)
    assertEquals(before.committedInputs, after.committedInputs)
}

internal fun ComposeView.imageInside(source: SemanticsNode) =
    mediaNodes(true).single {
        it.layoutInfo.isPlaced && it.positionInRoot == source.positionInRoot &&
            SemanticsActions.OnLongClick in it.config && SemanticsActions.OnClick in it.config
    }

internal fun ComposeView.checkRevealed(
    full: SemanticsNode,
    originalId: Int,
    image: SemanticsNode?,
    expected: Float,
    history: Rect,
) {
    assertEquals(originalId, full.id)
    assertEquals(expected, full.boundsInRoot.height)
    assertEquals(full.boundsInRoot, full.touchBoundsInRoot)
    assertEquals(history.top, full.boundsInRoot.top)
    if (image != null) {
        val opened = imageInside(full)
        assertEquals(image.id, opened.id)
        assertTrue(opened.computeEffectiveAlpha() > TRANSPARENT)
        assertTrue(timelineNode().boundsInRoot.bottom < history.bottom)
        assertEquals(full.boundsInRoot, opened.boundsInRoot)
        assertEquals(full.boundsInRoot, opened.touchBoundsInRoot)
    } else {
        val summary = timelineText("Summary")
        assertTrue(summary.layoutInfo.isPlaced && summary.computeEffectiveAlpha() > TRANSPARENT)
    }
}
