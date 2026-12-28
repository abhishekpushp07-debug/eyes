package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.replyBubble
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.timeline.LocalPhotoRoute
import studio.apps.chat.timeline.PhotoRoute
import studio.apps.chat.timeline.PhotoRoutes
import studio.kernel.ThreadId

private const val ORIGIN = 0
private const val PHOTO_WIDTH = 240
private const val PHOTO_HEIGHT = 53
private const val HEADER_LEFT = 280
private const val TARGET = 48
private const val MESSAGE = 7

internal class RoutedPhoto {
    val thread = ThreadId("test")
    val routes = PhotoRoutes(thread) { true }
    val hits = mutableListOf<String>()
    var height by mutableIntStateOf(PHOTO_HEIGHT)
    var childOffset by mutableIntStateOf(ORIGIN)
    var header by mutableIntStateOf(TARGET)
    var headerCut by mutableIntStateOf(ORIGIN)
    var allowed by mutableStateOf(true)
    private val more = PressBounds(mutableStateOf(null))
    private val route = PhotoRoute(routes, MESSAGE) { allowed }
    private val actions = PhotoActions({ hits += "open" }, { hits += "hold" }, description = "Photo")
    private val swipe = SwipeTarget(SwipeReply(false, { hits += "tick" }, { hits += "reply" }), false) { false }

    @Composable
    fun show() {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            val button = Modifier.offset(x = HEADER_LEFT.dp).offset { IntOffset(ORIGIN, -headerCut) }
            Box(routes.more(button.size(TARGET.dp, header.dp), more))
            withMessageActions({ true }) {
                Box(Modifier.offset { IntOffset(ORIGIN, height - PHOTO_HEIGHT) }.messageBounds()) {
                    CompositionLocalProvider(LocalPhotoRoute provides route) {
                        swipe.replyBubble("Reply", false, {}) { picture() }
                    }
                }
            }
        }
    }

    @Composable
    private fun picture() {
        Box(Modifier.offset { IntOffset(ORIGIN, childOffset) }) {
            photoBubbleView(PhotoBubble("12.30", false), DpSize(PHOTO_WIDTH.dp, PHOTO_HEIGHT.dp), actions) {
                Box(Modifier.fillMaxSize())
            }
        }
    }
}
