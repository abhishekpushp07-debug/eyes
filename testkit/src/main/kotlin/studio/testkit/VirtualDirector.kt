package studio.testkit

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import studio.kernel.WallClock

public data class TimedState<S>(
    val atMs: Long,
    val state: S,
)

/** A director or session, its collectors and the scripted player all share one virtual-time queue. */
@OptIn(ExperimentalCoroutinesApi::class)
public class VirtualDirector<D, S>(
    build: (CoroutineScope, WallClock) -> D,
    states: (D) -> StateFlow<S>,
) : AutoCloseable {
    private val history = mutableListOf<TimedState<S>>()
    private var failure: Throwable? = null
    private var epochOffset = ZERO
    public val scheduler: TestCoroutineScheduler = TestCoroutineScheduler()
    public val nowMs: Long get() = scheduler.currentTime
    public val clock: WallClock =
        object : WallClock {
            override fun monotonicMs(): Long = nowMs

            override fun epochMs(): Long = nowMs + epochOffset
        }
    public val scope: CoroutineScope =
        CoroutineScope(StandardTestDispatcher(scheduler) + CoroutineExceptionHandler { _, error -> failure = error })
    public val director: D = build(scope, clock)

    init {
        observe(states(director)) { history.add(TimedState(nowMs, it)) }
    }

    /** Collect immediately, even for consecutive updates in the same virtual millisecond. */
    public fun <T> observe(
        flow: Flow<T>,
        collect: suspend (T) -> Unit,
    ): Job = scope.launch(UnconfinedTestDispatcher(scheduler)) { flow.collect(collect) }

    public fun setEpochMs(value: Long) {
        epochOffset = value - nowMs
    }

    public fun after(
        ms: Long,
        action: () -> Unit,
    ): Job =
        scope.launch {
            delay(ms)
            action()
        }

    public fun advance(ms: Long) {
        scheduler.advanceTimeBy(ms)
        scheduler.runCurrent()
        failure?.let { throw it }
    }

    public fun advanceUntilIdle() {
        scheduler.advanceUntilIdle()
        failure?.let { throw it }
    }

    public fun timeline(): List<TimedState<S>> = history.toList()

    override fun close() {
        scope.cancel()
        scheduler.runCurrent()
        failure?.let { throw it }
    }

    private companion object {
        const val ZERO = 0L
    }
}
