import java.nio.file.Path

/** Bind the task and descriptor accessors once, before registering the listeners. */
internal class TestEvents<T : Any, D : Any>(
    owner: ProducerSwitch,
    scratch: Path,
    inventory: List<Pair<T, List<Pair<String, String>>>>,
    private val path: (T) -> String,
    private val suite: (D) -> String?,
    private val name: (D) -> String,
) : AutoCloseable {
    private val registered = inventory.map { (task, tests) ->
        val id = path(task)
        require(id.startsWith(':') && id.drop(1).split(':').all { it.isNotBlank() && it == it.trim() })
        task to ProducerSwitch.Producer(id, task, tests.map { (cls, leaf) -> reportId(cls, leaf) })
    }
    private val reports = TaskReports(owner, registered.map { it.second }, scratch)

    private fun checkPaths() {
        for ((task, producer) in registered) {
            require(path(task) == producer.path) { "Producer changed after completion: ${producer.path}" }
        }
    }

    private inline fun <R> event(task: T, block: (String) -> R): R = try {
        block(path(task))
    } catch (failure: Throwable) {
        close()
        throw failure
    }

    fun start(task: T) = event(task) { reports.start(task, it) }

    fun before(task: T, leaf: D) = event(task) {
        reports.beforeTest(task, it, leaf, suite(leaf), name(leaf))
    }

    fun after(task: T, leaf: D, passed: Boolean) = event(task) {
        reports.afterTest(task, it, leaf, passed, reportId(requireNotNull(suite(leaf)), name(leaf)))
    }

    fun finish(task: T, outcome: ProducerSwitch.Outcome) = event(task) {
        reports.finish(task, it, outcome)
    }

    fun complete(
        success: Boolean,
        inputs: () -> ProducerSwitch.Inputs,
        effect: (List<LedgerEligibility.Row>) -> Unit,
    ) = reports.complete(success, {
        checkPaths()
        inputs()
    }) { rows ->
        checkPaths()
        effect(rows)
    }

    override fun close() = reports.close()
}
