package studio.ui.phone.outside

import studio.engine.director.RevealedWorld
import studio.engine.director.sentBy
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.AppDef
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.phone.notify.AppNotice

/** Apps that live outside the story. The title knows their names, and they speak only through the phone. */
internal const val OUTSIDE = "external"
private const val NOTICE = "app.notice"

/** An app of the outside without a picture of its own is known by its first letter, on Home as in its notices. */
internal val AppDef.letter: String?
    get() = if (kind == OUTSIDE) AppNotice(id, label, "").letter else null

/** Everything the app has said so far, wherever its notice came in, and what was told in its own place. */
internal fun RevealedWorld.outsideRows(app: AppDef): List<AppLine> {
    val told = items(OpContext.InApp(app.id)).filterNot { it is Item.Pill && it.event.kind == NOTICE }
    return (sentBy(app.label) + told).sortedBy(Item::seq).mapNotNull(Item::row)
}

/** What the player has not looked at yet, with the line for which the story waits. */
internal fun SessionState.unreadOf(app: AppDef): Int {
    val seen = viewState.player.dismissedNotices
    return view.sentBy(app.label).count { it.seq !in seen } +
        director.notices.count { it.context == OpContext.InApp(app.id) }
}

/** Until its first word an app of the outside has no place on Home: its name would tell what is still to come. */
internal fun SessionState.isStillUnknown(app: AppDef): Boolean =
    app.kind == OUTSIDE && unreadOf(app) == NONE && view.outsideRows(app).isEmpty()

/** What the phone asks for the app stands in its dialog, and a card he earned has its place elsewhere. */
private fun Item.row(): AppLine? {
    if (this is Item.Narration) return AppLine(seq, beats.joinToString(AppLine.BETWEEN), narrated = true)
    val said =
        when (this) {
            is Item.Pill -> event.fields["text"] ?: event.fields["label"]
            is Item.Bubble -> (body as? Body.Text)?.text
            else -> null
        }?.takeIf(String::isNotBlank) ?: return null
    val head = said.substringBefore(AppLine.BETWEEN).takeIf { it != said }
    return AppLine(seq, said.substringAfter(AppLine.BETWEEN), head, at?.clock?.format())
}

private const val NONE = 0
