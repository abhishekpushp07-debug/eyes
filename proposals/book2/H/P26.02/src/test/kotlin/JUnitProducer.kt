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

/** Local JUnit 4 worker. The supervisor registers the unfiltered inventory before calling this. */
internal fun <T : Any> runJUnitTask(
    task: T,
    events: TestEvents<T, Description>,
    request: org.junit.runner.Request,
): Boolean {
    val output = events.start(task) ?: return false
    try {
        val cases = mutableListOf<Pair<String, String>>()
        val junit = org.junit.runner.JUnitCore()
        junit.addListener(JUnitProducer(task, events))
        junit.addListener(object : RunListener() {
            override fun testFinished(test: Description) {
                cases.add(test.className to test.methodName)
            }
        })
        val result = junit.run(request)
        if (!result.wasSuccessful() || result.ignoreCount != 0 || result.assumptionFailureCount != 0 ||
            result.runCount == 0 || result.runCount != cases.size
        ) {
            events.close()
            return false
        }
        // Use character references for tabs and line breaks that XML attribute parsing would turn into spaces.
        val builder = DocumentBuilderFactory.newDefaultInstance().newDocumentBuilder()
        val writer = TransformerFactory.newDefaultInstance().newTransformer()
        for ((index, entry) in cases.groupBy { it.first }.entries.withIndex()) {
            val (suite, leaves) = entry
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
            java.nio.file.Files.newOutputStream(output.resolve("TEST-$index.xml")).use { stream ->
                writer.transform(DOMSource(document), StreamResult(stream))
            }
        }
        return events.finish(task, ProducerSwitch.Outcome.FRESH)
    } catch (failure: Throwable) {
        events.close()
        throw failure
    }
}
