package studio.apps.chat.info

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.rememberChatStyle
import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.VisibleInfo
import studio.ui.kit.Studio

/** Render the same visible rows in the clock's own scrolling list, without chat read or answer actions. */
public fun groupInfoArtifact(cast: Cast): @Composable (VisibleInfo) -> Unit =
    content@{ info ->
        val lex = Studio.lexicon
        val projection = remember(cast, lex) { cast.groupProjection(lex) } ?: return@content
        val page =
            remember(projection, info) {
                val group = cast.threads.singleOrNull { it.id == info.page.thread && it.kind == ThreadKind.GROUP }
                group?.let { projection.render(ThreadLabel(it.id, it.kind, it.title), info, emptySet()) }
            } ?: return@content
        val style = rememberChatStyle(cast, lex, INFO_AVATAR_DP)
        groupInfoContent(page, style.row, InfoActions({}))
    }

internal fun Cast.groupProjection(lex: Lexicon): GroupProjection? {
    val player = contacts.singleOrNull { it.kind == ContactKind.ME } ?: return null
    val words = GroupLexicon(lex) { it.date.format() + " · " + it.clock.format() }
    return GroupProjection(words, contacts, player.id)
}
