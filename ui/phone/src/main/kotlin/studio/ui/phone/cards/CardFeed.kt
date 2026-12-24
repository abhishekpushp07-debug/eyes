package studio.ui.phone.cards

import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.kernel.CardId
import studio.script.model.ir.OpContext

private typealias CardDelivery = (EarnedCard<CardId>, CardMoment) -> Unit

/** One owner per episode. Seed a re-created owner from the last published prefix before subscribing. */
internal class CardFeed(
    contexts: Iterable<OpContext>,
    restored: RevealedWorld? = null,
) {
    private val sources = contexts.distinct()

    private data class Pending(
        val card: EarnedCard<CardId>,
        val moment: CardMoment,
        var deliver: CardDelivery?,
    )

    private val pending = ArrayDeque<Pending>()
    private var draining = false
    private var through = START
    private val moments = CardMoments<CardId>(emptyList())

    init {
        if (restored != null) {
            for ((_, item) in awards(restored)) moments.reveal(item.card(), conversationOpen = false)
        }
    }

    fun shelf(series: CardId): List<EarnedCard<CardId>> = moments.shelf(series)

    fun update(
        state: SessionState,
        deliver: CardDelivery,
    ) = updateWhile(state, { true }, deliver)

    /** A synchronous callback may pause or replace its playback before the next queued item. */
    fun updateWhile(
        state: SessionState,
        ready: () -> Boolean,
        deliver: CardDelivery,
    ) {
        if (!accepts(state)) return
        if (state.view.revealed > through) collect(state, deliver)
        if (draining || pending.isEmpty()) return
        draining = true
        try {
            while (pending.isNotEmpty() && ready()) {
                val next = pending.removeFirst()
                (next.deliver ?: deliver)(next.card, next.moment)
            }
        } finally {
            draining = false
            // A failure or interruption leaves the unconsumed tail for the next valid frame.
            // Never retain a callback owned by a detached screen.
            for (item in pending) item.deliver = null
        }
    }

    private fun collect(
        state: SessionState,
        deliver: CardDelivery,
    ) {
        val screen = state.director
        for ((context, item) in awards(state.view)) {
            val card = item.card()
            val open = context is OpContext.InThread && !screen.locked && screen.focus == context
            val moment = moments.reveal(card, open) ?: continue
            pending.addLast(Pending(card, moment, deliver))
        }
    }

    private fun accepts(state: SessionState): Boolean {
        if (state.status != SessionStatus.PLAYING && state.status != SessionStatus.EPISODE_ENDED) return false
        val screen = state.director
        if (screen.mode == DirectorMode.PAUSED || screen.gate != null) return false
        return state.view.revealed == screen.revealed && screen.revealed >= through
    }

    private fun awards(view: RevealedWorld): List<Pair<OpContext, Item.CardEarned>> {
        val earned = mutableListOf<Pair<OpContext, Item.CardEarned>>()
        for (context in sources) {
            val items = view.items(context)
            for (index in items.indices.reversed()) {
                val item = items[index]
                if (item.seq <= through) break
                if (item is Item.CardEarned) earned.add(context to item)
            }
        }
        through = view.revealed
        earned.sortBy { it.second.seq }
        return earned
    }

    private fun Item.CardEarned.card() = EarnedCard(series, n, text)

    private companion object {
        const val START = 0
    }
}
