package studio.engine.social

import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.story.Tally

/** The last number that was counted by this minute. */
internal fun List<Tally>.countedAt(minute: StoryInstant?): Long? =
    lastOrNull { minute != null && it.at <= minute }?.count

/** A row of the writer is no proof that somebody is there: a page opens with the first word its owner has said here. */
internal fun FeedSource.account(who: ContactId): Social.AccountView? {
    if (lines.none { (it.item as? Item.Bubble)?.from == who }) return null
    val rows = tables.flatMap { it.account }.filter { it.who == who }
    val row = rows.lastOrNull() ?: return null
    return Social.AccountView(row.about, row.picture, rows.flatMap { it.followers }.countedAt(minute))
}
