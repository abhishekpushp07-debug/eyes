import java.nio.file.Path
import java.util.IdentityHashMap
import org.junit.runner.Request
import org.junit.runner.Runner
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.junit.runner.Description
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunListener

/** One JUnit 4 request per task. An assumption still receives testFinished. */
internal class JUnitProducer<T : Any>(
    private val task: T,
    private val events: TestEvents<T, Description>,
) : RunListener() {
    override fun testStarted(test: Description) {
        events.before(task, test)
    }

    override fun testFinished(test: Description) {
        events.after(task, test, true)
    }

    // Retire even on class-level failure without an active leaf.
    override fun testIgnored(test: Description) = events.close()
    override fun testAssumptionFailure(failure: Failure) = events.close()
    override fun testFailure(failure: Failure) = events.close()
}

/** Resolve each request once. Discovery and execution must use the same runner. */
internal class JUnitTasks<T : Any> private constructor(
    owner: ProducerSwitch,
    scratch: Path,
    scheduled: List<T>,
    plan: List<Pair<TestEvents.Requirement, List<T>>>,
    path: (T) -> String,
    expectedCases: List<Pair<T, List<Pair<String, String>>>>,
    resolve: (T) -> Runner,
) : AutoCloseable {
    companion object {
        // Shared class selection. Construct runners only after checking the graph and freezing paths.
        fun <T : Any> classTasks(
            owner: ProducerSwitch,
            scratch: Path,
            scheduled: List<T>,
            plan: List<Pair<TestEvents.Requirement, List<T>>>,
            path: (T) -> String,
            classes: List<Class<*>>,
            expectedCases: List<Pair<T, List<Pair<String, String>>>>,
        ): JUnitTasks<T> {
            val selected = classes.toTypedArray()
            require(selected.isNotEmpty() && selected.distinct().size == selected.size)
            return JUnitTasks(owner, scratch, scheduled.toList(), plan, path, expectedCases) {
                Request.classes(*selected).runner
            }
        }

        private fun <T : Any> checkedRequests(
            tasks: List<T>,
            expected: List<Pair<T, Runner>>,
            request: (T) -> Request,
        ): (T) -> Runner {
            val selection = IdentityHashMap<T, Runner>()
            for ((task, runner) in expected) {
                require(!selection.containsValue(runner)) { "Shared JUnit runner" }
                require(selection.put(task, runner) == null) { "Duplicate JUnit task" }
            }
            require(selection.size == tasks.size && tasks.all { selection.containsKey(it) }) {
                "Wrong JUnit task selection"
            }
            return { task ->
                val runner = request(task).runner
                require(runner === selection[task]) { "Unexpected JUnit runner" }
                runner
            }
        }
    }

    // Custom runners still require a trusted independent supervisor.
    constructor(
        owner: ProducerSwitch,
        scratch: Path,
        scheduled: List<T>,
        plan: List<Pair<TestEvents.Requirement, List<T>>>,
        path: (T) -> String,
        expected: List<Pair<T, Runner>>,
        expectedCases: List<Pair<T, List<Pair<String, String>>>>,
        request: (T) -> Request,
    ) : this(owner, scratch, scheduled.toList(), plan, path, expectedCases, checkedRequests(scheduled, expected, request))

    // Freeze every variant before the first path or request callback.
    private val rosters = expectedCases.let { entries ->
        val byTask = IdentityHashMap<T, Map<Pair<String, String>, Int>>()
        for ((task, cases) in entries) {
            require(cases.isNotEmpty() && byTask.put(task, cases.groupingBy { it }.eachCount()) == null) {
                "Empty or repeated JUnit roster"
            }
        }
        require(byTask.size == scheduled.size && scheduled.all { byTask.containsKey(it) }) {
            "Wrong JUnit roster selection"
        }
        byTask
    }


    private val runners = IdentityHashMap<T, Runner>()
    private val events = enrollTests(
        owner, scratch, scheduled, plan, path, Description::getClassName, Description::getMethodName,
    ) { task ->
        val runner = resolve(task)
        require(!runners.containsValue(runner)) { "Shared JUnit runner" }
        runners[task] = runner
        val cases = discoveredCases(
            runner.description, Description::getChildren, Description::getClassName, Description::getMethodName,
        )
        require(rosters[task] == cases.groupingBy { it }.eachCount()) { "Unexpected JUnit cases" }
        cases
    }

    fun run(task: T): Boolean {
        val runner = runners[task]
        if (runner == null) {
            close()
            return false
        }
        return runJUnitTask(task, events, runner)
    }

    fun completeBooks(
        success: Boolean,
        docs: Path,
        parseIndex: (Path) -> Any?,
        effect: (List<LedgerEligibility.Row>) -> Unit,
    ) = events.completeBooks(success, docs, parseIndex, effect)

    override fun close() = events.close()
}

private fun <T : Any> runJUnitTask(
    task: T,
    events: TestEvents<T, Description>,
    runner: Runner,
): Boolean {
    if (events.start(task) == null) return false
    try {
        val cases = mutableListOf<Pair<String, String>>()
        val junit = org.junit.runner.JUnitCore()
        junit.addListener(JUnitProducer(task, events))
        junit.addListener(object : RunListener() {
            override fun testFinished(test: Description) {
                cases.add(test.className to test.methodName)
            }
        })
        val result = junit.run(runner)
        if (!result.wasSuccessful() || result.ignoreCount != 0 || result.assumptionFailureCount != 0 ||
            result.runCount == 0 || result.runCount != cases.size
        ) {
            events.close()
            return false
        }
        // Use character references for tabs and line breaks that XML attribute parsing would turn into spaces.
        val builder = DocumentBuilderFactory.newDefaultInstance().newDocumentBuilder()
        val writer = TransformerFactory.newDefaultInstance().newTransformer()
        for ((suite, leaves) in cases.groupBy { it.first }) {
            val document = builder.newDocument()
            val root = document.createElement("testsuite")
            document.appendChild(root)
            root.setAttribute("name", suite)
            root.setAttribute("tests", leaves.size.toString())
            for (count in listOf("skipped", "failures", "errors")) root.setAttribute(count, "0")
            for ((cls, name) in leaves) {
                val leaf = document.createElement("testcase")
                leaf.setAttribute("classname", cls)
                leaf.setAttribute("name", name)
                root.appendChild(leaf)
            }
            events.writeReport(task) { stream ->
                writer.transform(DOMSource(document), StreamResult(stream))
            }
        }
        return events.finish(task, ProducerSwitch.Outcome.FRESH)
    } catch (failure: Throwable) {
        events.close()
        throw failure
    }
}
