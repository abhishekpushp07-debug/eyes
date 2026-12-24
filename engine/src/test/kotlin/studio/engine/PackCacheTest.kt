package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.engine.save.AtomicStore
import studio.engine.session.CachedPacks
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackCache
import studio.engine.session.PackSource
import studio.engine.session.cached
import studio.engine.session.trimCache
import studio.engine.world.EpisodeKey
import studio.kernel.ContentHash
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.EpisodePack
import studio.testkit.FakeWallClock
import studio.testkit.TestDispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class PackCacheTest {
    @Test
    fun unindexedSourcesShareOneActiveReadButNeverAcrossSessions() =
        runTest {
            val key = checkNotNull(miniSave().current).key
            var reads = NONE
            val source =
                object : PackSource by SamplePacks() {
                    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
                        reads++
                        delay(DELAY_MS)
                        return Outcome.Ok(sample(episode = key.episode).second)
                    }
                }
            val dispatchers = TestDispatchers(testScheduler).dispatchers

            fun open() = source.cached(backgroundScope, dispatchers, emptyMap(), {}) { _, _ -> error("No index") }
            val first = open()
            val pending = async { first.episode(key) }
            assertEquals(first.episode(key), pending.await())
            first.trimCache()
            assertIs<Outcome.Ok<EpisodePack>>(first.episode(key))
            assertEquals(FIRST, reads)
            assertIs<Outcome.Ok<EpisodePack>>(open().episode(key))
            assertEquals(SECOND, reads)
        }

    @Test
    fun aLateResumeWarmsItsSuccessorWithoutSelectingItAndTrimKeepsTheActiveEpisode() =
        runTest {
            val file =
                finishedEpisode(
                    sample()
                        .first.manifest.id.value,
                    READY_MS,
                ).before
            val store = AtomicStore(MemoryFileSpace())
            assertIs<Outcome.Ok<Unit>>(store.save(file))
            val first = checkNotNull(file.current).key
            val second = first.copy(episode = SECOND)
            val hashes = listOf(first, second).associateWith { Hash.sha256(byteArrayOf(it.episode.toByte())) }
            val reads = mutableListOf<EpisodeKey>()
            val selected = mutableListOf<EpisodeKey>()
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val source =
                SamplePacks().cached(backgroundScope, dispatchers, hashes, selected::add) { key, digest ->
                    assertEquals(hashes.getValue(key), digest)
                    reads.add(key)
                    Outcome.Ok(sample(episode = key.episode).second)
                }
            val io = dispatchers.io as CoroutineDispatcher
            val loader = Loader(backgroundScope, source, { store }, FakeWallClock(), io, io)
            val session = checkNotNull(loader.open(first.title).getOrNull())
            runCurrent()
            assertEquals(listOf(first, second), reads)
            assertEquals(listOf(first), selected)
            source.episode(second)
            assertEquals(listOf(first, second), reads)
            assertIs<CachedPacks>(source).history(first)
            assertEquals(listOf(first, second), selected)
            source.trimCache()
            assertEquals(setOf(hashes.getValue(second)), source.cache.keys())
            session.intent(Intent.Close)
            runCurrent()
        }

    @Test
    fun sharesConcurrentReadsAndWarmsOnlyAfterNinetyPercent() =
        runTest {
            val decoded = mutableListOf<ContentHash>()
            val cache =
                PackCache(backgroundScope, TestDispatchers(testScheduler).dispatchers) {
                    decoded.add(it)
                    delay(DELAY_MS)
                    Outcome.Ok(it)
                }
            val a = Hash.sha256(byteArrayOf(FIRST.toByte()))
            val b = Hash.sha256(byteArrayOf(SECOND.toByte()))
            val c = Hash.sha256(byteArrayOf(THIRD.toByte()))
            val first = async { cache.open(a) }
            assertEquals(Outcome.Ok(a), cache.open(a))
            assertEquals(Outcome.Ok(a), first.await())
            cache.progress(a, THRESHOLD, OPS, b)
            runCurrent()
            assertEquals(listOf(a), decoded)
            repeat(THIRD) { cache.progress(a, AFTER_THRESHOLD, OPS, b) }
            advanceTimeBy(READY_MS)
            assertEquals(listOf(a, b), decoded)
            assertEquals(Outcome.Ok(b), cache.open(b))
            cache.progress(a, OPS, OPS, c)
            assertEquals(setOf(a, b), cache.keys())
            cache.progress(b, OPS, OPS, c)
            assertEquals(setOf(b, c), cache.keys())
            cache.trim()
            assertEquals(setOf(b), cache.keys())
        }

    @Test
    fun aFailedTransitionLeavesThePlayingEpisodeWarmAcrossTrim() =
        runTest {
            val first = Hash.sha256(byteArrayOf(FIRST.toByte()))
            val second = Hash.sha256(byteArrayOf(SECOND.toByte()))
            val reads = mutableListOf<ContentHash>()
            val cache =
                PackCache(backgroundScope, TestDispatchers(testScheduler).dispatchers) {
                    reads.add(it)
                    if (it == first) {
                        Outcome.Ok(it)
                    } else {
                        Outcome.Err(listOf(Problem(ProblemCode.ASSET_MISSING, Severity.ERROR, "Unavailable")))
                    }
                }
            assertEquals(Outcome.Ok(first), cache.open(first))
            assertIs<Outcome.Err>(cache.open(second))
            cache.trim()
            assertEquals(setOf(first), cache.keys())
            assertEquals(Outcome.Ok(first), cache.open(first))
            assertEquals(listOf(first, second), reads)
        }

    @Test
    fun transientFailureIsNotCached() =
        runTest {
            var count = NONE
            val cache =
                PackCache(backgroundScope, TestDispatchers(testScheduler).dispatchers) {
                    if (++count == FIRST) {
                        Outcome.Err(listOf(Problem(ProblemCode.ASSET_MISSING, Severity.ERROR, "Unavailable")))
                    } else {
                        Outcome.Ok(it)
                    }
                }
            val hash = Hash.sha256(byteArrayOf())
            assertIs<Outcome.Err>(cache.open(hash))
            assertEquals(Outcome.Ok(hash), cache.open(hash))
        }
}

private const val DELAY_MS = 10L
private const val FIRST = 1
private const val SECOND = 2
private const val THIRD = 3
private const val THRESHOLD = 90
private const val OPS = 100
private const val AFTER_THRESHOLD = 91
private const val READY_MS = 11L
private const val NONE = 0
