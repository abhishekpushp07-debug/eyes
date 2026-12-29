import java.util.IdentityHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** One owner per checkout. All edits and local effects must use this same owner. */
internal class ProducerSwitch : AutoCloseable {
    private val lock = ReentrantLock(true)
    private var closed = false
    private var active: Invocation? = null
    private var selected: Invocation? = null

    private fun <T> serialized(action: () -> T): T {
        check(!lock.isHeldByCurrentThread) { "Nested checkout operation" }
        return lock.withLock(action)
    }

    enum class Outcome { FRESH, FAILED, FILTERED, FROM_CACHE, UP_TO_DATE, SKIPPED }

    // Use distinct case IDs for each parameter binding, never just the display label.
    class Producer(val path: String, val task: Any, val cases: List<String>)

    private class Slot(val path: String, val remaining: MutableSet<String>) {
        var started = false
    }

    fun open(tasks: List<Producer>): Invocation = serialized {
        check(!closed && active == null)
        Invocation(tasks).also { active = it }
    }

    inner class Invocation internal constructor(tasks: List<Producer>) {
        private val waiting = IdentityHashMap<Any, Slot>()

        init {
            require(tasks.isNotEmpty())
            val names = mutableSetOf<String>()
            for (producer in tasks) {
                val cases = producer.cases.toMutableSet()
                require(cases.isNotEmpty() && cases.size == producer.cases.size && cases.none { it.isBlank() })
                require(producer.path.isNotBlank() && names.add(producer.path))
                require(waiting.put(producer.task, Slot(producer.path, cases)) == null)
            }
        }

        private fun event(task: Any, path: String, accept: (Slot) -> Boolean): Boolean = serialized {
            if (active !== this) return@serialized false
            val slot = waiting[task]
            if (slot == null || slot.path != path || !accept(slot)) {
                retire()
                return@serialized false
            }
            if (waiting.isEmpty()) selected = this
            true
        }

        // Only the registered task may start. Abort the read if this returns false.
        fun beforeRead(task: Any, path: String) = event(task, path) { slot ->
            val first = !slot.started
            slot.started = true
            first
        }

        fun result(task: Any, path: String, caseId: String, passed: Boolean) = event(task, path) { slot ->
            slot.started && passed && slot.remaining.remove(caseId)
        }

        // Called after the task's event stream closes and its report agrees with the callbacks.
        fun drained(task: Any, path: String, outcome: Outcome) = event(task, path) { slot ->
            if (!slot.started || slot.remaining.isNotEmpty() || outcome != Outcome.FRESH) {
                false
            } else {
                waiting.remove(task)
                true
            }
        }

        fun cancel() = serialized {
            if (active === this) retire()
        }

        // The effect itself runs under the owner, never on a detached permission.
        fun consume(localEffect: () -> Unit): Boolean = serialized {
            if (selected !== this) return@serialized false
            retire()
            localEffect()
            true
        }
    }

    private fun retire() {
        selected = null
        active = null
    }

    fun edit(localWrite: () -> Unit) = serialized {
        check(!closed)
        retire()
        localWrite()
    }

    override fun close() = serialized {
        closed = true
        retire()
    }
}
