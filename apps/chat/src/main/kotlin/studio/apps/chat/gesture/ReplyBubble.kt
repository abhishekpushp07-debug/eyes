package studio.apps.chat.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import studio.apps.chat.PressBounds
import studio.apps.chat.composer.replyAction
import studio.apps.chat.media.directPhotoAction
import studio.apps.chat.media.photoBounds
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.LocalPhotoRoute

/** A text bubble owns its own message description, click, long press and accessible reply. */
internal val LocalMessageReply = staticCompositionLocalOf<Modifier> { Modifier }

@Composable
internal fun SwipeTarget.replyBubble(
    label: String,
    text: Boolean,
    glyph: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val route = LocalPhotoRoute.current
    if (!text && route != null) {
        val press = remember(route) { PressBounds(mutableStateOf(null)) }
        val respond =
            rememberControlAction {
                reply.onReply()
                true
            }
        route.bindReply(press, respond)
        val direct = press.directPhotoAction(route) { replyShort }
        val parent =
            press
                .photoBounds { route.replyShort = it }
                .semantics {
                    if (direct != null) {
                        customActions = listOf(CustomAccessibilityAction(label) { direct() && respond() })
                    }
                }
        val target = remember(this, direct) { copy(reply = reply.guarded(direct)) }
        swipeReply(target, glyph, parent, content = content)
        return
    }
    val action = Modifier.replyAction(label, reply.onReply)
    if (text) {
        CompositionLocalProvider(LocalMessageReply provides action) {
            swipeReply(this@replyBubble, glyph, content = content)
        }
    } else {
        swipeReply(this, glyph, action, content = content)
    }
}
