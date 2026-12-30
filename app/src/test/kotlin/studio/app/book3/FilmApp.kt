package studio.app.book3

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.TestDispatcher
import studio.app.AppGraph
import studio.app.FrameApp
import studio.app.TestGraph
import studio.kernel.WallClock
import java.util.concurrent.Executors
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

/**
 * On the clock of the test everything runs on the thread that draws, and there a pack opens no file: a tool would never
 * get a picture. Here the background keeps that clock, but works on a thread beside it, one step after the other.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class FilmApp : FrameApp() {
    override fun createGraph(): AppGraph {
        val beside = Beside(tasks.dispatchers.default[ContinuationInterceptor] as TestDispatcher)
        return TestGraph(tasks.dispatchers.copy(default = beside), source(), Frames()).graph
    }

    /** A save that waits counts the same milliseconds as the story. */
    private inner class Frames : WallClock {
        override fun monotonicMs(): Long = tasks.scheduler.currentTime

        override fun epochMs(): Long = tasks.scheduler.currentTime
    }
}

@OptIn(InternalCoroutinesApi::class)
private class Beside(
    private val clock: TestDispatcher,
) : CoroutineDispatcher(),
    Delay {
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "beside").apply { isDaemon = true } }

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) = clock.dispatch(context, Runnable { worker.submit(block).get() })

    override fun scheduleResumeAfterDelay(
        timeMillis: Long,
        continuation: CancellableContinuation<Unit>,
    ) = clock.scheduleResumeAfterDelay(timeMillis, continuation)

    override fun invokeOnTimeout(
        timeMillis: Long,
        block: Runnable,
        context: CoroutineContext,
    ): DisposableHandle = clock.invokeOnTimeout(timeMillis, block, context)
}
