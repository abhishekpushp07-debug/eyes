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
    val route = LocalPhotoRoute.current?.takeUnless { text }
    val allowed = replyPermission(route?.canReply ?: reply.canReply)
    val target: SwipeTarget
    val action: Modifier
    if (route != null) {
        val press = remember(route) { PressBounds(mutableStateOf(null)) }
        val respond =
            rememberControlAction {
                if (!allowed()) return@rememberControlAction false
                reply.onReply()
                true
            }
        route.bindReply(press, respond)
        val direct = press.directPhotoAction(route) { replyShort && canReply() }
        action =
            press
                .photoBounds { route.replyShort = it }
                .semantics {
                    if (direct != null) {
                        customActions = listOf(CustomAccessibilityAction(label) { direct() && respond() })
                    }
                }
        target =
            remember(this, direct, allowed) {
                copy(reply = reply.guarded { allowed() && direct?.invoke() == true })
            }
    } else {
        action = Modifier.replyAction(label, allowed, reply.onReply)
        target = remember(this, allowed) { copy(reply = reply.guarded(allowed)) }
    }
    // A shade retires the photo route. Keep the same row and image mounted underneath.
    if (text) {
        CompositionLocalProvider(LocalMessageReply provides action) {
            swipeReply(target, glyph, content = content)
        }
    } else {
        swipeReply(target, glyph, action, content = content)
    }
}

@Composable
private fun replyPermission(canReply: () -> Boolean): () -> Boolean {
    val issued = canReply()
    return rememberControlAction { issued && canReply() }
}
