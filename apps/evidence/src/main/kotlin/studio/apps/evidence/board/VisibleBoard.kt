package studio.apps.evidence.board

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.evidence.picker.handle
import studio.apps.evidence.picker.place
import studio.engine.query.Pins
import studio.engine.query.Selectors
import studio.engine.query.Selectors.PinOrigin
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.ir.Body

/**
 * Only a held ID may resolve its grant label. Offers never trigger a lookup.
 * Keep observed acquisition order across updates, even when saves and grants interleave.
 */
internal fun Selectors.visibleBoards(
    episode: String,
    words: Lexicon,
    grant: (PinId) -> HeldPin?,
    recent: EvidenceRecents? = null,
): Flow<BoardState> =
    flow {
        val rows = linkedMapOf<String, HeldPin>()
        pins.distinctUntilChanged(::sameInventory).collect { visible ->
            val next = linkedMapOf<String, HeldPin>()
            for (id in visible.held) {
                next[id.value] = rows[id.value] ?: id.held(grant)?.identifiedBy(pinOrigin(id)) ?: continue
            }
            val bookmarks = visible.saved.associateBy { it.handle() }
            recent?.board(bookmarks, visible.held)
            for ((key, saved) in bookmarks) {
                next[key] = rows[key] ?: bookmark(key, saved, episode, words)
            }
            rows.keys.retainAll(next.keys)
            rows.putAll(next)
            emit(orderedBoard(rows.values.map { it.named(visible.names[it.key]) }, recent))
        }
    }

internal fun orderedBoard(
    seen: List<HeldPin>,
    recent: EvidenceRecents?,
): BoardState {
    val ordered = recent?.newest(seen.asReversed(), HeldPin::key)?.asReversed() ?: seen
    return BoardState(ordered)
}

private fun sameInventory(
    before: Pins,
    after: Pins,
): Boolean = before.held == after.held && before.saved == after.saved && before.names == after.names

/** What he calls it, once he has called it something. */
private fun HeldPin.named(name: String?): HeldPin = if (name == null) this else copy(title = name)

private fun PinId.held(grant: (PinId) -> HeldPin?): HeldPin? =
    grant(this)?.takeIf {
        !it.player && it.key == value && it.title.isNotBlank() && it.source.label.isNotBlank()
    }

private fun HeldPin.identifiedBy(origin: PinOrigin?): HeldPin {
    if (origin == null) return this
    val row = PinSource(origin.seq.toString(), origin.label, origin.thread.value, source.episode, origin.image)
    return copy(source = row)
}

private fun Selectors.bookmark(
    key: String,
    saved: PlayerPin,
    episode: String,
    words: Lexicon,
): HeldPin {
    val mine = words.text(LexKeys.EVIDENCE_MINE)
    val location = pinOrigin(PinId(key))
    val label = location?.let { place(saved, it, words) }?.takeIf { it.isNotBlank() } ?: mine
    val origin = PinSource(saved.seq.toString(), label, saved.thread.value, episode, location?.image)
    return HeldPin(key, "$mine ${saved.seq}", excerpt(saved), origin, true)
}

/** What was kept, not what the message says now. */
private fun Selectors.excerpt(saved: PlayerPin): String {
    val message = kept(saved) as? Item.Bubble ?: return ""
    return when (val body = message.body) {
        is Body.Text -> body.text
        is Body.Media -> body.caption
        is Body.Doc -> body.name
        is Body.Forward -> body.what
    }
}
