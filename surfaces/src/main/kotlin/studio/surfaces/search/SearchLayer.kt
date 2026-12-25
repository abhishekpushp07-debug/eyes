package studio.surfaces.search

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.ui.kit.Studio
import studio.ui.kit.components.Avatar
import studio.ui.kit.components.GroupAvatar
import studio.ui.phone.shell.LocalSearchCoverage

/** Chat owns the visible conversation behind the overlay. A minimized search gives focus back to the chat. */
@Composable
internal fun searchLayer(
    minimized: Boolean,
    overChat: Boolean,
    minimize: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box {
        if (overChat && !minimized) {
            LocalSearchCoverage.current?.invoke()
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Studio.colors.scrim)
                    .pointerInput(minimize) { detectTapGestures { minimize() } },
            )
        }
        val panel =
            when {
                minimized -> Modifier
                overChat -> Modifier.fillMaxWidth()
                else -> Modifier.fillMaxSize()
            }
        Column(panel.background(Studio.colors.surface0).padding(Studio.dimens.space12)) { content() }
    }
}

/** Only project the conversation name the session has already published. */
@Composable
internal fun searchAvatar(
    thread: ThreadId,
    label: String?,
    kind: ThreadKind?,
) {
    val size = Studio.dimens.space32
    if (label == null || kind == ThreadKind.GROUP) {
        GroupAvatar(size)
    } else {
        val profile =
            remember(thread, label, kind) {
                val type = if (kind == ThreadKind.UNKNOWN_NUMBER) ContactKind.UNKNOWN_NUMBER else ContactKind.PERSON
                Contact(ContactId(thread.value), label, kind = type)
            }
        Avatar(profile, size)
    }
}
