package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.phone.shell.PageBackHandler

private const val WHOLE = 1f

/**
 * The [room], and while he [reads] them the written answers of its question over it. The room stays under them as he left
 * it, but nobody hears it and no finger goes through to it. Back leads into it again.
 */
@Composable
internal fun WithWritten(
    reads: Boolean,
    back: () -> Unit,
    answers: @Composable () -> Unit,
    room: @Composable () -> Unit,
) = Box {
    Box(if (reads) Modifier.clearAndSetSemantics {} else Modifier) { room() }
    if (!reads) return@Box
    PageBackHandler(back)
    Column(Modifier.matchParentSize().background(Studio.colors.surface0).pointerInput(Unit) {}) {
        Box(Modifier.fillMaxWidth().weight(WHOLE)) { answers() }
        QuietButton(
            Studio.lexicon.text(LexKeys.CHAT_BACK),
            back,
            Modifier.padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8),
        )
    }
}
