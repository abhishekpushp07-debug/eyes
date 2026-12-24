package studio.engine.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import studio.kernel.AppDispatchers
import studio.kernel.ContentHash
import studio.kernel.Outcome

/** Share in-flight decodes too. Dropping a cache reference never cancels a caller's active read. */
internal class PackCache<P>(
    private val scope: CoroutineScope,
    private val dispatchers: AppDispatchers,
    private val decode: suspend (ContentHash) -> Outcome<P>,
) {
    private val cached = linkedMapOf<ContentHash, Deferred<Outcome<P>>>()
    private var current: ContentHash? = null

    public suspend fun open(hash: ContentHash): Outcome<P> = get(hash, active = true).await()

    public fun progress(
        hash: ContentHash,
        opIndex: Int,
        opCount: Int,
        next: ContentHash?,
    ) {
        if (next == null || opCount <= ZERO || opIndex.toLong() * PERCENT <= opCount.toLong() * PREFETCH) return
        val request =
            synchronized(this) {
                if (current != hash) return
                get(next, active = false)
            }
        request.start()
    }

    @Synchronized
    public fun trim() {
        cached.keys.retainAll { it == current }
    }

    @Synchronized
    internal fun keys(): Set<ContentHash> = cached.keys.toSet()

    @Synchronized
    private fun get(
        hash: ContentHash,
        active: Boolean,
    ): Deferred<Outcome<P>> {
        val old = current
        if (active) current = hash
        cached[hash]?.let { return it }
        val keep = if (active) old else current
        cached.keys.retainAll { it == keep }
        val request =
            scope.async(dispatchers.io, start = CoroutineStart.LAZY) {
                val result = decode(hash)
                if (result is Outcome.Err) {
                    synchronized(this@PackCache) {
                        if (cached[hash] == coroutineContext[kotlinx.coroutines.Job]) cached.remove(hash)
                    }
                }
                result
            }
        cached[hash] = request
        request.invokeOnCompletion { error ->
            if (error != null) {
                synchronized(this) {
                    if (cached[hash] === request) cached.remove(hash)
                }
            }
        }
        return request
    }

    private companion object {
        const val ZERO = 0
        const val PERCENT = 100
        const val PREFETCH = 90
    }
}
