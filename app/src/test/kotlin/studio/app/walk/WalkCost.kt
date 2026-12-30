package studio.app.walk

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import studio.app.AppGraph
import studio.app.SchedulerClock
import studio.app.TestGraph
import java.lang.ref.WeakReference
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

/** The app, and whoever touches its disc outside the worker for it is written down: on a phone a finger would wait for it. */
internal open class WatchedApp : WalkApp(NamedWalkApp().title) {
    private val worker by lazy { Worker(tasks.dispatchers.io[ContinuationInterceptor] as CoroutineDispatcher) }

    /** The name of the first own function that touched the disc where nobody may. */
    val strayed: MutableSet<String> = mutableSetOf()
    var touched: Int = NEVER
        private set

    override fun createGraph(): AppGraph {
        val watched = tasks.dispatchers.copy(io = worker)
        return TestGraph(watched, source(), SchedulerClock(tasks.scheduler)) {
            touched++
            if (!worker.busy) {
                strayed +=
                    Throwable().stackTrace.first { ".app." in it.className && "Test" !in it.className }.toString()
            }
        }.graph
    }

    private companion object {
        const val NEVER = 0
    }

    private class Worker(
        private val real: CoroutineDispatcher,
    ) : CoroutineDispatcher() {
        var busy = false
            private set

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) = real.dispatch(context) {
            busy = true
            try {
                block.run()
            } finally {
                busy = false
            }
        }
    }
}

/** What an evening leaves behind in the memory when it is over. */
internal class Leftovers {
    private val past = mutableListOf<WeakReference<Any>>()

    fun add(thing: Any) {
        past += WeakReference(thing)
    }

    /** How many of them are still held by somebody. */
    fun alive(): Int {
        repeat(ROUNDS) {
            System.gc()
            System.runFinalization()
        }
        return past.count { it.get() != null }
    }

    fun heap(): Long {
        alive()
        return Runtime.getRuntime().run { totalMemory() - freeMemory() }
    }

    private companion object {
        const val ROUNDS = 3
    }
}
