package studio.engine.query

import studio.engine.director.RevealedWorld
import studio.engine.query.ThreadBirth.Position
import studio.engine.query.ThreadBirth.Reveal
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.OpContext.InThread

/** The world retains the destination. A saved private cursor also retains its original source for exact retries. */
internal fun RevealedWorld.restoreThreadDelivery(
    earlier: Iterable<Reveal> = emptyList(),
    cursor: Reveal? = null,
): Outcome<ThreadDelivery> {
    val episode = raw.episode.episode
    val at = Position(episode, revealed)
    if (episode < 1 || (cursor != null && cursor.at != at)) return invalidRestore()
    val history = mutableMapOf<Position, Reveal>()
    for (event in earlier) {
        val pos = event.at
        if (pos.seq == 0 && event.destination != null) return invalidRestore()
        if (pos.episode >= episode || (pos.seq < 0 && pos.episode != 1) || history.put(pos, event) != null) {
            return invalidRestore()
        }
    }

    // Read only the endpoints of each visible prefix. Seed history repeats at every episode start.
    for (thread in raw.threads.keys) {
        val prefix = items(InThread(thread))
        if (prefix.isEmpty()) continue
        val first = prefix.first().seq
        val last = prefix.last().seq
        for (seq in if (first == last) listOf(first) else listOf(first, last)) {
            val pos = Position(if (seq < 0) 1 else episode, seq)
            val item = Reveal(pos, thread)
            val previous = history.put(pos, item)
            if (seq == 0 || (previous != null && (seq > 0 || previous != item))) return invalidRestore()
        }
    }

    // A scene or app reveal must also advance the cursor, including when there are no conversations.
    if (cursor != null && cursor.destination != history[at]?.destination) return invalidRestore()
    history[at] = cursor ?: history[at] ?: Reveal(at)
    return ThreadDelivery.resume(history.values)
}

private fun invalidRestore(): Outcome.Err =
    Outcome.Err(listOf(Problem(ProblemCode.ENGINE_INVARIANT, Severity.ERROR, "Inconsistent thread restore")))
