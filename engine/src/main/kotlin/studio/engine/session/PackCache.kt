package studio.engine.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.ContentHash
import studio.kernel.Outcome
import studio.script.model.ir.EpisodePack

/** Share in-flight decodes too. Dropping a cache reference never cancels a caller's active read. */
internal class PackCache<P>(
    private val scope: CoroutineScope,
    private val dispatchers: AppDispatchers,
    private val decode: suspend (ContentHash) -> Outcome<P>,
) {
    private val cached = linkedMapOf<ContentHash, Deferred<Outcome<P>>>()
    private var current: ContentHash? = null

    public suspend fun open(hash: ContentHash): Outcome<P> {
        val request = get(hash)
        val result = request.await()
        if (result is Outcome.Ok) {
            synchronized(this) {
                // A trim during a read may have released the new entry. Failed reads never replace the active one.
                if (hash !in cached) {
                    cached.keys.retainAll { it == current }
                    cached[hash] = request
                }
                current = hash
            }
        }
        return result
    }

    internal suspend fun history(hash: ContentHash): Outcome<P> = get(hash).await()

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
                get(next)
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
    private fun get(hash: ContentHash): Deferred<Outcome<P>> {
        cached[hash]?.let { return it }
        cached.keys.retainAll { it == current }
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

/** Selection changes recovery ownership. Neither prefetch nor reading history may change it. */
internal class CachedPacks(
    private val source: PackSource,
    private val digests: Map<EpisodeKey, ContentHash>,
    private val selected: (EpisodeKey) -> Unit,
    val cache: PackCache<EpisodePack>,
) : PackSource by source {
    private val opening = Mutex()
    private var unindexed: Pair<EpisodeKey, EpisodePack>? = null

    /** While this session lasts, everybody who asks for this episode gets the edition in which it is being played. */
    @Volatile var begun: EpisodePack? = null

    private fun begun(key: EpisodeKey) = begun?.takeIf { it.isEpisode(key) }?.let { Outcome.Ok(it) }

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        val pack = begun(key) ?: digests[key]?.let { cache.open(it) } ?: direct(key)
        if (pack is Outcome.Ok) selected(key)
        return pack
    }

    /** Older sources lack a verified index. Share one successful active read for this session only. */
    private suspend fun direct(key: EpisodeKey): Outcome<EpisodePack> {
        if (digests.isNotEmpty()) return source.episode(key)
        return opening.withLock {
            val current = unindexed
            if (current?.first == key) return@withLock Outcome.Ok(current.second)
            source.episode(key).map {
                unindexed = key to it
                it
            }
        }
    }

    suspend fun history(key: EpisodeKey): Outcome<EpisodePack> =
        begun(key) ?: digests[key]?.let { cache.history(it) } ?: source.episode(key)

    fun progress(
        key: EpisodeKey,
        opIndex: Int,
        opCount: Int,
    ) {
        val current = digests[key] ?: return
        cache.progress(current, opIndex, opCount, digests[key.copy(episode = key.episode.inc())])
    }
}
