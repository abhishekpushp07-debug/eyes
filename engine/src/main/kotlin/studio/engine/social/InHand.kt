package studio.engine.social

import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.query.incomingMessages
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ir.OpContext

/** The pages of [app] on the phone in hand. A title that is one phone has them all on it. */
internal fun RevealedWorld.pages(app: AppId): List<ThreadDef> {
    val pages = raw.cast.pages(app)
    val hand = Phones.handAt(this, revealed)?.phone ?: return pages
    // The id of a conversation begins with the phone it lies on, up to the first hyphen.
    return pages.filter { it.id.value.substringBefore('-') == hand.value }
}

/**
 * Whether [item] is there by [minute]. Only a change of phone sets the clock back, and what stood on a phone after that
 * minute stands there again when its time comes. A title that is one phone never asks.
 */
internal fun RevealedWorld.isDue(
    item: Item,
    minute: StoryInstant? = storyClock,
): Boolean {
    val at = item.at
    return at == null || minute == null || at <= minute || Phones.handAt(this, revealed) == null
}

/** Whether [item] came while the phone in hand was in the hand. Always so in a title that is one phone. */
internal fun SessionState.isOfThisPhone(item: Item): Boolean {
    val hand = Phones.inHand(this) ?: return true
    return Phones.handAt(this, item.seq)?.phone == hand.phone
}

/** The lines of others on [page] that the player has not had before him, the oldest first. */
internal fun SessionState.fresh(page: ThreadId): List<Int> {
    val through = readThrough[page] ?: Int.MIN_VALUE
    val rows = view.items(OpContext.InThread(page))
    return view
        .incomingMessages()[page]
        .orEmpty()
        .takeLastWhile { it > through }
        .filter { seq -> view.isDue(rows[rows.binarySearchBy(seq) { it.seq }]) }
}
