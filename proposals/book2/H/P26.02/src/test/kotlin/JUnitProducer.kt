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
        val factory = javax.xml.stream.XMLOutputFactory.newDefaultFactory()
        for ((index, entry) in cases.groupBy { it.first }.entries.withIndex()) {
            val (suite, leaves) = entry
            java.nio.file.Files.newOutputStream(output.resolve("TEST-$index.xml")).use { stream ->
                val xml = factory.createXMLStreamWriter(stream, "UTF-8")
                try {
                    xml.writeStartElement("testsuite")
                    xml.writeAttribute("name", suite)
                    xml.writeAttribute("tests", leaves.size.toString())
                    for (count in listOf("skipped", "failures", "errors")) xml.writeAttribute(count, "0")
                    for ((cls, name) in leaves) {
                        xml.writeEmptyElement("testcase")
                        xml.writeAttribute("classname", cls)
                        xml.writeAttribute("name", name)
                    }
                    xml.writeEndElement()
                    xml.writeEndDocument()
                } finally {
                    xml.close()
                }
            }
        }
        return events.finish(task, ProducerSwitch.Outcome.FRESH)
    } catch (failure: Throwable) {
        events.close()
        throw failure
    }
}
