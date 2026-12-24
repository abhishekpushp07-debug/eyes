package studio.apps.evidence.board

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.evidence.picker.handle
import studio.engine.query.Pins
import studio.engine.query.Selectors
import studio.engine.query.Selectors.PinOrigin
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

/**
 * Only a held ID may resolve its grant label. Offers never trigger a lookup.
 * Keep observed acquisition order across updates, even when saves and grants interleave.
 */
internal fun Selectors.visibleBoards(
    episode: String,
    mine: String,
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
                next[key] = rows[key] ?: saved.bookmark(key, episode, mine, pinOrigin(PinId(key)), excerpt(saved))
            }
            rows.keys.retainAll(next.keys)
            rows.putAll(next)
            emit(orderedBoard(rows.values.toList(), recent))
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
): Boolean = before.held == after.held && before.saved == after.saved

private fun PinId.held(grant: (PinId) -> HeldPin?): HeldPin? =
    grant(this)?.takeIf {
        !it.player && it.key == value && it.title.isNotBlank() && it.source.label.isNotBlank()
    }

private fun HeldPin.identifiedBy(origin: PinOrigin?): HeldPin {
    if (origin == null) return this
    val row = PinSource(origin.seq.toString(), origin.label, origin.thread.value, source.episode, origin.image)
    return copy(source = row)
}

private fun PlayerPin.bookmark(
    key: String,
    episode: String,
    mine: String,
    location: PinOrigin?,
    excerpt: String,
): HeldPin {
    val label = location?.label?.takeIf { it.isNotBlank() } ?: mine
    val origin = PinSource(seq.toString(), label, thread.value, episode, location?.image)
    return HeldPin(key, "$mine $seq", excerpt, origin, true)
}

private suspend fun Selectors.excerpt(saved: PlayerPin): String {
    val rows = timeline(OpContext.InThread(saved.thread)).first().items
    val message = rows.getOrNull(rows.binarySearchBy(saved.seq) { it.seq }) as? Item.Bubble ?: return ""
    return when (val body = message.body) {
        is Body.Text -> body.text
        is Body.Media -> body.caption
        is Body.Doc -> body.name
        is Body.Forward -> body.what
    }
}
