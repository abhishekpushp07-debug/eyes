import java.io.OutputStream
import java.nio.file.Path
import java.util.IdentityHashMap

/** Bind the task and descriptor accessors once, before registering the listeners. */
internal class TestEvents<T : Any, D : Any>(
    owner: ProducerSwitch,
    scratch: Path,
    inventory: List<Pair<T, List<Pair<String, String>>>>,
    private val path: (T) -> String,
    private val suite: (D) -> String?,
    private val name: (D) -> String,
    plan: List<Pair<Requirement, List<T>>> = emptyList(),
) : AutoCloseable {
    data class Requirement(val pocket: String, val module: String, val test: String)

    private val registered = inventory.map { (task, tests) ->
        val id = path(task)
        require(id.startsWith(':') && id.drop(1).split(':').all { it.isNotBlank() && it == it.trim() })
        task to ProducerSwitch.Producer(id, task, tests.map { (cls, leaf) -> reportId(cls, leaf) })
    }
    // Freeze the plan before opening the checkout. Never pick a variant from completed reports.
    private val required = buildMap<Requirement, MutableSet<String>> {
        val paths = IdentityHashMap<T, String>()
        val suites = mutableSetOf<Pair<String, String>>()
        for ((index, entry) in registered.withIndex()) {
            val (task, producer) = entry
            paths[task] = producer.path
            for ((cls, _) in inventory[index].second) suites.add(producer.path to cls)
        }
        for ((key, tasks) in plan) {
            require(tasks.isNotEmpty()) { "$key: missing producer" }
            val producers = getOrPut(key) { mutableSetOf() }
            for (task in tasks) {
                val id = requireNotNull(paths[task]) { "$key: unregistered producer" }
                require(producers.add(id)) { "$key: duplicate producer" }
            }
        }
        for ((key, producers) in this) {
            LedgerEligibility.requireProducer(key.pocket, key.module, key.test, producers, suites)
        }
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

    fun writeReport(task: T, write: (OutputStream) -> Unit) = event(task) {
        reports.writeReport(task, it, write)
    }

    fun finish(task: T, outcome: ProducerSwitch.Outcome) = event(task) {
        reports.finish(task, it, outcome)
    }

    fun completeBooks(
        success: Boolean,
        docs: Path,
        parseIndex: (Path) -> Any?,
        effect: (List<LedgerEligibility.Row>) -> Unit,
    ) = complete(success, {
        bookInputs(docs, parseIndex) { id, module, test ->
            required[Requirement(id, module, test)].orEmpty()
        }
    }, effect)

    fun complete(
        success: Boolean,
        inputs: () -> ProducerSwitch.Inputs,
        effect: (List<LedgerEligibility.Row>) -> Unit,
    ) = reports.complete(success, {
        checkPaths()
        val data = inputs()
        if (required.isNotEmpty()) {
            val credited = data.rows.filter { it.status in setOf("done", "pending-live", "pending-device") }
                .mapTo(hashSetOf()) { it.id }
            val unmatched = required.filterKeys { it.pocket in credited }.toMutableMap()
            for (book in data.books) for (item in book) {
                if (item.id !in credited) continue
                for (test in item.tests) {
                    val key = Requirement(item.id, item.module, test)
                    val expected = unmatched.remove(key)
                    require(expected != null && expected == item.producers[test]) { "$key: producer plan mismatch" }
                }
            }
            require(unmatched.isEmpty()) { "${unmatched.keys.first()}: planned producer missing from index" }
        }
        data
    }) { rows ->
        checkPaths()
        effect(rows)
    }

    override fun close() = reports.close()
}

/** Snapshot the unfiltered discovery tree before running the task. Never infer cases from the report. */
internal fun <D : Any> discoveredCases(
    root: D,
    children: (D) -> List<D>,
    suite: (D) -> String?,
    method: (D) -> String?,
): List<Pair<String, String>> = buildList {
    val pending = ArrayDeque<D>()
    val seen = IdentityHashMap<D, Boolean>()
    pending.add(root)
    while (pending.isNotEmpty()) {
        val node = pending.removeLast()
        require(seen.put(node, true) == null) { "Repeated discovery node" }
        val nested = children(node)
        if (nested.isNotEmpty()) {
            pending.addAll(nested.asReversed())
        } else {
            val cls = requireNotNull(suite(node)) { "Missing test class" }
            val name = requireNotNull(method(node)) { "Empty suite or missing test method in $cls" }
            require(cls.isNotBlank() && name.isNotBlank())
            add(cls to name)
        }
    }
}

/** Check task identity against the selected graph before asking any runner for its tree. */
internal fun <T : Any> discoverInventory(
    scheduled: List<T>,
    plan: List<Pair<TestEvents.Requirement, List<T>>>,
    discover: (T) -> List<Pair<String, String>>,
): List<Pair<T, List<Pair<String, String>>>> {
    val tasks = scheduled.toList()
    val selected = IdentityHashMap<T, Boolean>()
    for (task in tasks) require(selected.put(task, true) == null) { "Repeated task in graph" }
    val seen = mutableMapOf<TestEvents.Requirement, IdentityHashMap<T, Boolean>>()
    for ((key, producers) in plan) {
        require(producers.isNotEmpty()) { "$key: missing producer" }
        val assigned = seen.getOrPut(key) { IdentityHashMap() }
        for (task in producers) {
            require(selected.containsKey(task)) { "$key: planned producer absent from graph" }
            require(assigned.put(task, true) == null) { "$key: duplicate producer" }
        }
    }
    return tasks.map { it to discover(it).toList() }
}

/** Discovery may call user code. Bind the checked task objects from the same pre-discovery snapshot. */
internal fun <T : Any, D : Any> enrollTests(
    owner: ProducerSwitch,
    scratch: Path,
    scheduled: List<T>,
    plan: List<Pair<TestEvents.Requirement, List<T>>>,
    path: (T) -> String,
    suite: (D) -> String?,
    name: (D) -> String,
    discover: (T) -> List<Pair<String, String>>,
): TestEvents<T, D> {
    val frozen = plan.map { (key, tasks) -> key to tasks.toList() }
    val tasks = scheduled.toList()
    val paths = IdentityHashMap<T, String>()
    for (task in tasks) paths[task] = path(task)
    fun checkedPath(task: T): String {
        val expected = paths[task] ?: return path(task)
        require(path(task) == expected) { "Selected producer changed: $expected" }
        return expected
    }
    val inventory = discoverInventory(tasks, frozen) { task ->
        checkedPath(task)
        discover(task).also { checkedPath(task) }
    }
    // A later runner can also rename an earlier task. Recheck all before opening the checkout.
    return TestEvents(owner, scratch, inventory, ::checkedPath, suite, name, frozen)
}
