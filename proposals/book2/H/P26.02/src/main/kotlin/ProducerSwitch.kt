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

    // Enrol the actual task instances before reading any producer input.
    fun open(tasks: List<Pair<String, Any>>): Invocation = serialized {
        check(!closed && active == null)
        Invocation(tasks).also { active = it }
    }

    inner class Invocation internal constructor(tasks: List<Pair<String, Any>>) {
        private val waiting = IdentityHashMap<Any, String>()

        init {
            require(tasks.isNotEmpty())
            val names = mutableSetOf<String>()
            for ((path, task) in tasks) {
                require(path.isNotBlank() && names.add(path) && waiting.put(task, path) == null)
            }
        }

        // Call only from the drained producer verifier. A late callback cannot cancel a newer run.
        fun drained(task: Any, path: String, successful: Boolean): Boolean = serialized {
            if (active !== this) return@serialized false
            if (!successful || waiting.remove(task) != path || selected != null) {
                retire()
                return@serialized false
            }
            if (waiting.isEmpty()) selected = this
            true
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
