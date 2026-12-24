package studio.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.session.Autosave
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class AutosaveTest {
    @Test
    fun aBurstKeepsTheLastCompleteSnapshotAndFlushWaitsForDurability() {
        val writes = mutableListOf<Int>()
        val state = MutableStateFlow(ZERO)
        VirtualDirector(
            { scope, clock ->
                val io = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Autosave<Int>(scope, io, clock) {
                    delay(WRITE_MS)
                    writes.add(it)
                    true
                }
            },
            { state },
        ).use { v ->
            val writer = v.director
            repeat(INPUTS) {
                writer.offer(it.inc(), input = true)
                v.advance(INTERVAL)
            }
            val durable = CompletableDeferred<Boolean>()
            v.scope.launch { durable.complete(writer.flush()) }
            v.advance(NOW)
            assertFalse(durable.isCompleted)
            v.advance(WRITE_MS)
            assertTrue(durable.isCompleted)
            assertTrue(writes.size <= LIMIT)
            assertEquals(INPUTS, writes.last())
            System.out.appendLine("Autosave writes for $INPUTS inputs: ${writes.size}")
            writer.close()
        }
    }

    @Test
    fun revealsAreThrottledAndTheLastOneIsEventuallyPersisted() {
        val writes = mutableListOf<Long>()
        val state = MutableStateFlow(ZERO)
        VirtualDirector(
            { scope, clock ->
                val io = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Autosave<Int>(scope, io, clock) {
                    writes.add(clock.monotonicMs())
                    state.value = it
                    true
                }
            },
            { state },
        ).use { v ->
            repeat(INPUTS) {
                v.director.offer(it.inc(), input = false)
                v.advance(REVEAL_MS)
            }
            v.advanceUntilIdle()
            assertTrue(writes.size > ONE)
            assertTrue(writes.zipWithNext().all { (first, second) -> second - first >= PROGRESS_MS })
            assertEquals(INPUTS, state.value)
            v.director.close()
        }
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val NOW = 0L
        const val INPUTS = 50
        const val LIMIT = 3
        const val INTERVAL = 20L
        const val WRITE_MS = 80L
        const val REVEAL_MS = 100L
        const val PROGRESS_MS = 2_000L
    }
}
