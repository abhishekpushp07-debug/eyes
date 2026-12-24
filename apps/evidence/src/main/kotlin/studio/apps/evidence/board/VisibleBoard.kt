package studio.apps.evidence.board

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import studio.engine.query.Pins
import studio.engine.query.Selectors
import studio.engine.query.Selectors.PinOrigin
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.kernel.ThreadId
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
): Flow<BoardState> =
    flow {
        val rows = linkedMapOf<String, HeldPin>()
        pins.distinctUntilChanged(::sameInventory).collect { visible ->
            val next = linkedMapOf<String, HeldPin>()
            for (id in visible.held) {
                next[id.value] = rows[id.value] ?: id.held(grant)?.identifiedBy(pinOrigin(id)) ?: continue
            }
            val bookmarks = visible.saved.associateBy { it.key() }
            val threads =
                if (bookmarks.keys.all { it in rows }) {
                    emptyMap()
                } else {
                    threadRows.first().associate { it.id to it.title }
                }
            for ((key, saved) in bookmarks) {
                next[key] = rows[key] ?: saved.bookmark(key, episode, mine, threads, excerpt(saved))
            }
            rows.keys.retainAll(next.keys)
            rows.putAll(next)
            emit(BoardState(rows.values.toList()))
        }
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

// Let the VM encode its own bookmark handles. Constructing a value here dispatches no input.
private fun PlayerPin.key(): String = Input.Present(FIRST_INTERACTION, this).pin.value

private fun PlayerPin.bookmark(
    key: String,
    episode: String,
    mine: String,
    threads: Map<ThreadId, String>,
    excerpt: String,
): HeldPin {
    val label = threads[thread]?.takeIf { it.isNotBlank() } ?: mine
    val origin = PinSource(seq.toString(), label, thread.value, episode)
    return HeldPin(key, "$mine $seq", excerpt, origin, true)
}

private const val FIRST_INTERACTION = 0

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
