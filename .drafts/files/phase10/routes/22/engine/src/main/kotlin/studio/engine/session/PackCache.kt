package studio.engine.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.EpisodePack

/** One cache per installed catalog. A decoder never races a foreground request for the same episode. */
public class PackCache(
    private val scope: CoroutineScope,
    private val source: PackSource,
    private val io: CoroutineDispatcher,
) {
    private val decoder = Mutex()
    private val entries = mutableMapOf<String, Entry>()
    private var active: Entry? = null
    private var pending: EpisodeKey? = null

    public suspend fun current(
        key: EpisodeKey,
        contentHash: String? = null,
    ): Outcome<EpisodePack> =
        withContext(io) {
            decoder.withLock {
                val result = lookup(key, contentHash)
                result.map { pack ->
                    activate(key, pack)
                    pack
                }
            }
        }

    /** Call with the next op index. The current episode is the only one allowed to start prefetch. */
    public fun progress(pc: Int) {
        val next = request(pc) ?: return
        scope.launch(io) {
            decoder.withLock {
                if (requested(next)) lookup(next, null).getOrNull()?.let { remember(next, it) }
            }
        }
    }

    /** Trimming invalidates an in-flight prefetch without waiting for disk. */
    public fun trim() {
        synchronized(entries) {
            pending = null
            entries.keys.retainAll(setOfNotNull(active?.hash))
        }
    }

    private suspend fun lookup(
        key: EpisodeKey,
        hash: String?,
    ): Outcome<EpisodePack> {
        val hit =
            synchronized(entries) {
                entries.values.firstOrNull { it.key == key && (hash == null || hash == it.hash) }
            }
        if (hit != null) return Outcome.Ok(hit.pack)
        return source.episode(key).flatMap { pack ->
            if (hash == null || pack.header.contentHash == hash) {
                Outcome.Ok(pack)
            } else {
                Outcome.Err(listOf(Problem(ProblemCode.PACK_HASH_MISMATCH, Severity.ERROR, "Episode changed")))
            }
        }
    }

    private fun activate(
        key: EpisodeKey,
        pack: EpisodePack,
    ) {
        synchronized(entries) {
            val next = Entry(key, pack)
            if (active?.hash == next.hash) return
            val previous = active
            entries.clear()
            if (previous != null && previous.key != key) entries[previous.hash] = previous
            entries[next.hash] = next
            active = next
            pending = null
        }
    }

    private fun request(pc: Int): EpisodeKey? =
        synchronized(entries) {
            val now = active ?: return null
            if (pc <= now.pack.ops.size * PREFETCH_AT || pending != null) return null
            val next = now.key.copy(episode = now.key.episode.inc())
            pending = next
            next
        }

    private fun requested(key: EpisodeKey): Boolean = synchronized(entries) { pending == key }

    private fun remember(
        key: EpisodeKey,
        pack: EpisodePack,
    ) {
        synchronized(entries) {
            if (pending != key) return
            entries.keys.retainAll(setOfNotNull(active?.hash))
            entries[pack.header.contentHash] = Entry(key, pack)
        }
    }

    private data class Entry(
        val key: EpisodeKey,
        val pack: EpisodePack,
    ) {
        val hash: String get() = pack.header.contentHash
    }

    private companion object {
        const val PREFETCH_AT = 0.90
    }
}
