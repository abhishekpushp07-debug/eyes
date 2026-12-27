package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val TRANSPARENT = 0f
private const val NOW = 0L
private const val TARGET = 48f
private const val OUTSIDE = -1f
private const val NO_META = 0
private const val FIRST_OFFSET = 0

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

internal fun MediaSession.checkStationaryHistory(before: SessionState) {
    checkHistoryUnchanged(before)
    assertEquals(before.viewState.scroll, director.state.value.viewState.scroll)
}

internal fun MediaSession.checkHistoryAnchor(
    before: SessionState,
    anchors: EvidenceAnchors,
) {
    val thread = assertNotNull(before.viewState.openThread)
    val after = director.state.value
    val scroll = after.viewState.scroll
    val anchor = assertNotNull(scroll[thread])
    assertTrue(anchor != before.viewState.scroll[thread] && anchor.offset >= FIRST_OFFSET)
    assertNotNull(anchors.source(thread, anchor.seq))
    assertEquals(before.viewState.scroll - thread, scroll - thread)
    assertEquals(before.lastRejection, after.lastRejection)
}

internal fun ComposeView.imageInside(source: SemanticsNode) =
    mediaNodes(true).single {
        it.layoutInfo.isPlaced && it.positionInRoot == source.positionInRoot &&
            SemanticsActions.OnLongClick in it.config && SemanticsActions.OnClick in it.config
    }

// A layout layer can sit between the photo and the swipe row that owns Reply.
private fun SemanticsNode.replyOwner() =
    generateSequence(parent) { it.parent }
        .takeWhile { it.boundsInRoot == boundsInRoot }
        .single { SemanticsActions.CustomActions in it.config }

internal fun ComposeView.checkClippedPhoto(
    source: SemanticsNode,
    words: Lexicon,
): SemanticsNode {
    // The placeholder keeps its stamp and identity while its two actions move to More.
    val image =
        mediaNodes(true).single {
            it.layoutInfo.isPlaced && it.positionInRoot == source.positionInRoot &&
                it.config.isMergingSemanticsOfDescendants && SemanticsProperties.Text in it.config
        }
    assertTrue(image.computeEffectiveAlpha() > TRANSPARENT)
    assertEquals(source.boundsInRoot, image.boundsInRoot)
    assertFalse(SemanticsActions.OnClick in image.config || SemanticsActions.OnLongClick in image.config)
    val reply = words.text(LexKeys.LIVE_REPLY_ACTION)
    assertEquals(source.id, image.replyOwner().id)
    assertFalse(source.config[SemanticsActions.CustomActions].single { it.label == reply }.action())
    val more = chatNodes().single { it.chatLabel() == words.text(LexKeys.CHAT_MORE) }
    assertTrue(assertNotNull(more.config[SemanticsActions.OnClick].action)())
    layoutChat()
    val options = popupNodes(this)
    val locked = options.option(reply)
    assertTrue(SemanticsProperties.Disabled in locked.config)
    assertFalse(SemanticsActions.OnClick in locked.config)
    val description = locked.config[SemanticsProperties.Text].last().text
    assertTrue(description.isNotBlank() && description != reply)
    assertEquals(image.chatLabel(), description)
    val show = words.text(LexKeys.MEDIA_SHOW_IN_CHAT)
    val active =
        listOf(LexKeys.CHAT_PHOTO, LexKeys.DECISION_SHOW_OPTIONS, LexKeys.CHAT_EARLIER_MESSAGE).map { key ->
            val item = options.option(words.text(key))
            val detail = if (key == LexKeys.CHAT_EARLIER_MESSAGE) show else description
            assertEquals(detail, item.config[SemanticsProperties.Text].last().text)
            assertFalse(SemanticsProperties.Disabled in item.config)
            assertNotNull(item.config[SemanticsActions.OnClick].action)
        }
    dismissHistoryMenu()
    assertTrue(active.none { it() })
    assertTrue(chatNodes().none { it.chatLabel() == words.text(LexKeys.LIVE_QUOTE_DISMISS) })
    return image
}

private fun List<SemanticsNode>.option(label: String): SemanticsNode {
    val item =
        single {
            it.config
                .getOrNull(SemanticsProperties.Text)
                ?.firstOrNull()
                ?.text == label
        }
    assertTrue(item.layoutInfo.isPlaced && item.computeEffectiveAlpha() > TRANSPARENT)
    assertTrue(item.boundsInRoot.width >= TARGET && item.boundsInRoot.height >= TARGET)
    assertTrue(item.touchBoundsInRoot.width >= TARGET && item.touchBoundsInRoot.height >= TARGET)
    return item
}

private fun ComposeView.dismissHistoryMenu() {
    val popup = WindowInspector.getGlobalWindowViews().single { it !== rootView }
    val now = SystemClock.uptimeMillis()
    val outside = MotionEvent.obtain(now, now, MotionEvent.ACTION_OUTSIDE, OUTSIDE, OUTSIDE, NO_META)
    try {
        assertTrue(popup.dispatchTouchEvent(outside))
    } finally {
        outside.recycle()
    }
    layoutChat()
    assertTrue(popupNodes(this).isEmpty())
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
        assertEquals(originalId, opened.replyOwner().id)
        assertTrue(opened.computeEffectiveAlpha() > TRANSPARENT)
        assertTrue(timelineNode().boundsInRoot.bottom < history.bottom)
        assertEquals(full.boundsInRoot, opened.boundsInRoot)
        assertEquals(full.boundsInRoot, opened.touchBoundsInRoot)
    } else {
        val summary = timelineText("Summary")
        assertTrue(summary.layoutInfo.isPlaced && summary.computeEffectiveAlpha() > TRANSPARENT)
    }
}

internal fun ComposeView.checkHistoryPause(
    button: SemanticsNode,
    backLabel: String,
    time: MediaSession,
) {
    val lifecycle = (context as ComponentActivity).lifecycle as LifecycleRegistry
    val nodes = chatNodes()
    val heading = nodes.single { SemanticsProperties.Heading in it.config && SemanticsActions.OnClick in it.config }
    val back = nodes.single { it.chatLabel() == backLabel }
    val retained = listOf(button, heading, back).map { assertNotNull(it.config[SemanticsActions.OnClick].action) }
    val before = time.director.state.value
    // Neither transition gets a frame to replace the retained action.
    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    assertEquals(Lifecycle.State.STARTED, lifecycle.currentState)
    val paused = retained.map { it() }
    assertEquals(before, time.director.state.value)
    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    assertEquals(Lifecycle.State.RESUMED, lifecycle.currentState)
    val resumed = retained.map { it() }
    assertEquals(before, time.director.state.value)
    assertEquals(listOf(false, false, false), paused)
    assertEquals(listOf(false, false, false), resumed)
}
