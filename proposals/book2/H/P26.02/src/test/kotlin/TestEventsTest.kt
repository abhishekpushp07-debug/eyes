import java.nio.file.Files
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TestEventsTest {
    @get:Rule val temp = TemporaryFolder()
    private data class Task(var path: String)
    private class Leaf(val className: String?, var name: String)
    private val owner = ProducerSwitch()
    private val task = Task(":a:test")
    private val leaf = Leaf("sample.Check", "item[1]")
    private fun listen() = TestEvents(
        owner, temp.root.toPath(), listOf(task to listOf("sample.Check" to "item[1]")),
        Task::path, Leaf::className, Leaf::name,
    )

    @Test fun moduleAndParameterReachTheLedgerThroughXmlAndEvents() {
        listen().use { events ->
            val dir = checkNotNull(events.start(task))
            check(events.before(task, leaf) && events.after(task, leaf, true))
            Files.writeString(dir.resolve("TEST-sample.Check.xml"),
                """<testsuite tests="1" skipped="0" failures="0" errors="0">
                <testcase classname="sample.Check" name="item[1]"/></testsuite>""")
            check(events.finish(task, ProducerSwitch.Outcome.FRESH))
            val definition = LedgerEligibility.Definition("item", setOf("JVM"), module = ":a", tests = listOf("Check"))
            val row = LedgerEligibility.Row("item", "done")
            check(events.complete(true, { ProducerSwitch.Inputs(listOf(listOf(definition)), listOf(row)) }) {
                check(it.single() == row)
            })
        }
    }

    @Test fun equalTaskCannotStandInForEnrolledInstance() {
        listen().use { check(it.start(task.copy()) == null && it.start(task) == null) }
    }

    @Test fun changingParameterOrTaskBetweenCallbacksCancelsCredit() {
        for (changeTask in listOf(false, true)) listen().use { events ->
            checkNotNull(events.start(task))
            check(events.before(task, leaf))
            if (changeTask) task.path = ":b:test" else leaf.name = "item[2]"
            check(!events.after(task, leaf, true))
            check(!events.complete(true, { error("read") }) { error("credit") })
            leaf.name = "item[1]"
        }
    }

    @Test fun invalidTaskPathsCannotReserveTheOwner() {
        for (invalid in listOf("test", ":a::test", ":a:", ":a: test")) {
            task.path = invalid
            check(runCatching { listen() }.exceptionOrNull() is IllegalArgumentException)
        }
        task.path = ":test"
        listen().use { checkNotNull(it.start(task)) }
    }

    @Test fun brokenDescriptorReleasesCheckoutEvenIfCallerCatchesFailure() {
        listen().use { events ->
            checkNotNull(events.start(task))
            check(events.before(task, leaf))
            leaf.name = ""
            check(runCatching { events.after(task, leaf, true) }.exceptionOrNull() is IllegalArgumentException)
            listen().use { checkNotNull(it.start(task)) }
        }
    }
}
