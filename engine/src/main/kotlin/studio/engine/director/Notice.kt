package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.Graphemes
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

internal fun TitlePack.notice(
    context: Ctx,
    item: Item,
): Notice {
    val bubble = item as? Item.Bubble
    val thread = context as? OpContext.InThread
    val fallback =
        cast.threads
            .firstOrNull { it.id == thread?.id }
            ?.title
            .orEmpty()
    val text = (bubble?.body as? Body.Text)?.text ?: fallback
    return Notice(context, bubble?.from, Graphemes.take(text, PREVIEW_LIMIT), NoticeKind.MESSAGE)
}

internal fun PersistentList<Notice>.clearing(context: Ctx?): PersistentList<Notice> =
    if (context == null || isEmpty()) this else removingAll { it.context == context }

private const val PREVIEW_LIMIT = 80
