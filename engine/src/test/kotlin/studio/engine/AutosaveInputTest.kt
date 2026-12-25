package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.session.Autosave
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals

internal class AutosaveInputTest {
    @Test
    fun aRevealDoesNotDelayATapAndAConflatedInputStillStartsTheInterval() {
        val writes = mutableListOf<Pair<Long, String>>()
        VirtualDirector(
            { scope, clock ->
                val io = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Autosave<String>(scope, io, clock) {
                    writes.add(clock.monotonicMs() to it)
                    true
                }
            },
            { MutableStateFlow(Unit) },
        ).use { time ->
            val writer = time.director
            writer.offer("reveal", input = false)
            time.advance(TAP)
            writer.offer("tap", input = true)
            time.advance(NOW)
            assertEquals(TAP to "tap", writes.last())
            writer.offer("second", input = true)
            writer.offer("second and reveal", input = false)
            time.advance(INTERVAL)
            writer.offer("third", input = true)
            time.advanceUntilIdle()
            val second = TAP + INTERVAL
            assertEquals(
                listOf(NOW to "reveal", TAP to "tap", second to "second and reveal", second + INTERVAL to "third"),
                writes,
            )
            writer.close()
        }
    }

    private companion object {
        const val NOW = 0L
        const val TAP = 2L
        const val INTERVAL = 500L
    }
}
