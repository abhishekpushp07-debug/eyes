package studio.apps.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import studio.engine.director.DirectorState
import studio.kernel.Graphemes
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

private const val FULL = 1f
private const val HALF = 2

/** Words of the player's own character on their way to a page. Without [open] they are deleted again. */
@Immutable
internal data class Draft(
    val words: String,
    val open: Boolean,
)

/** The story waits at this line, so it is shown wherever the feed stands. */
internal fun DirectorState.draft(pages: List<ThreadId>): Draft? {
    fun at(context: OpContext?) = context == focus && (context as? OpContext.InThread)?.id in pages
    val typing = composing
    val ghost = draft
    val whole = ready
    return when {
        typing != null && at(typing.context) -> Draft(Graphemes.take(typing.text, typing.typedGraphemes), true)
        whole != null && at(whole.context) -> Draft(whole.text, true)
        ghost != null && at(ghost.context) -> Draft(Graphemes.take(ghost.text, ghost.typedGraphemes), false)
        else -> null
    }
}

/**
 * One touch finishes the words, the next one puts them up. It is the only thing here that anybody else will see.
 * It stands under every page, so [place] says where the words go, or it would read as an answer to what is open.
 */
@Composable
internal fun DraftLine(
    draft: Draft,
    place: String,
    words: SocialWords,
    put: () -> Unit,
) {
    val size = Studio.dimens
    Row(
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.surface1)
            .atMostHalf()
            .padding(start = size.space16, end = size.space4, top = size.space8, bottom = size.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(FULL), Arrangement.spacedBy(size.space2)) {
            if (place.isNotEmpty()) Text(place, style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
            // It stands at the last word, where he writes, and he can draw it down to the first one.
            Text(draft.words, Modifier.verticalScroll(rememberScrollState(), reverseScrolling = true), Studio.type.body)
        }
        if (draft.open) {
            Pressable(put) {
                Text(
                    words[P63Words.DRAFT_POST],
                    Modifier.padding(horizontal = size.space12),
                    Studio.type.label,
                    Studio.colors.accent,
                )
            }
        }
    }
}

/** However long his words are, the page they go to keeps its place over them. */
private fun Modifier.atMostHalf() =
    layout { words, room ->
        val line = words.measure(room.copy(maxHeight = room.maxHeight / HALF))
        layout(line.width, line.height) { line.placeRelative(IntOffset.Zero) }
    }
