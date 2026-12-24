package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import studio.engine.session.PackCache
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.io.InputStream
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

internal class PackCacheTest {
    private val first = sample().second
    private val second = sample(episode = TWO).second
    private val key = EpisodeKey(first.header.title, first.header.season, ONE)
    private val next = key.copy(episode = TWO)

    @Test
    fun simultaneousRequestsAndNextEpisodeShareTheDecoder() =
        runTest {
            val source = CountingSource(first, second)
            val cache = PackCache(this, source, coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
            val a = async { cache.current(key) }
            val b = async { cache.current(key) }
            assertSame(a.await().getOrNull(), b.await().getOrNull())
            val threshold = first.ops.size * PREFETCH_PERCENT / FULL
            cache.progress(threshold)
            testScheduler.advanceUntilIdle()
            assertEquals(listOf(key), source.calls)
            repeat(TWO) { cache.progress(threshold.inc()) }
            testScheduler.advanceUntilIdle()
            assertEquals(listOf(key, next), source.calls)
            assertSame(second, cache.current(next).getOrNull())
            cache.trim()
            assertSame(second, cache.current(next).getOrNull())
            assertEquals(listOf(key, next), source.calls)
            assertSame(first, cache.current(key).getOrNull())
            assertEquals(listOf(key, next, key), source.calls)
        }

    @Test
    fun trimDuringDecodingDropsTheBackgroundResult() =
        runTest {
            val source = CountingSource(first, second)
            val cache = PackCache(this, source, coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
            cache.current(key)
            cache.progress(first.ops.size)
            yield()
            assertEquals(listOf(key, next), source.calls)
            cache.trim()
            testScheduler.advanceUntilIdle()
            assertSame(first, cache.current(key).getOrNull())
            assertSame(second, cache.current(next).getOrNull())
            assertEquals(listOf(key, next, next), source.calls)
        }

    @Test
    fun aNewHashCannotSilentlyReuseThePreviousVersion() =
        runTest {
            val source = CountingSource(first, second)
            val cache = PackCache(this, source, coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
            cache.current(key)
            val mismatch = assertIs<Outcome.Err>(cache.current(key, second.header.contentHash))
            assertEquals(ProblemCode.PACK_HASH_MISMATCH, mismatch.problems.single().code)
            assertEquals(listOf(key, key), source.calls)
        }

    private class CountingSource(
        private val first: EpisodePack,
        private val second: EpisodePack,
    ) : PackSource {
        val calls = mutableListOf<EpisodeKey>()

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
            calls.add(key)
            yield()
            return Outcome.Ok(if (key.episode == ONE) first else second)
        }

        override suspend fun titles(): List<TitleId> = error("No title scan")

        override suspend fun title(id: TitleId): Outcome<TitlePack> = error("No title load")

        override fun openAsset(
            title: TitleId,
            asset: AssetId,
        ): Outcome<InputStream> = error("No media read")
    }

    private companion object {
        const val PREFETCH_PERCENT = 90
        const val FULL = 100
        const val ONE = 1
        const val TWO = 2
    }
}
