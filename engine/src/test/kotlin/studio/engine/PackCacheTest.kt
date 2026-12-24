package studio.engine

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.engine.session.PackCache
import studio.kernel.ContentHash
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.testkit.TestDispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class PackCacheTest {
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
