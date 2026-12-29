import java.nio.file.Files
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.Description
import org.junit.runner.JUnitCore
import org.junit.runner.Request
import org.junit.runner.RunWith
import org.junit.runner.notification.RunListener
import org.junit.runners.Parameterized

class DiscoveryTest {
    @get:Rule val temp = TemporaryFolder()

    @RunWith(Parameterized::class)
    class Cases(private val n: Int) {
        companion object {
            @JvmStatic @Parameterized.Parameters(name = "case-{0}")
            fun inputs() = listOf(1, 2)
        }
        @Test fun item() = check(n > 0)
    }

    private fun discover(root: Description) =
        discoveredCases(root, Description::getChildren, Description::getClassName, Description::getMethodName)

    @Test fun emptyOrRecursiveSuiteCannotSilentlyRemoveCases() {
        val root = Description.createSuiteDescription("group")
        check(runCatching { discover(root) }.exceptionOrNull() is IllegalArgumentException)
        root.addChild(root)
        check(runCatching { discover(root) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun filteredRunCannotShrinkTheOriginalParameterizedInventory() {
        for (filtered in listOf(false, true)) {
            val request = Request.aClass(Cases::class.java)
            val root = request.runner.description
            val cases = discover(root)
            check(cases.map { it.second } == listOf("item[case-1]", "item[case-2]"))
            val task = Any()
            val key = TestEvents.Requirement("sample", ":a", Cases::class.java.name)
            val events = TestEvents(
                ProducerSwitch(), temp.root.toPath(), listOf(task to cases), { ":a:test" },
                Description::getClassName, Description::getMethodName, listOf(key to listOf(task)),
            )
            events.use {
                val output = checkNotNull(events.start(task))
                val xml = mutableListOf<String>()
                val junit = JUnitCore()
                junit.addListener(object : RunListener() {
                    override fun testStarted(test: Description) = check(events.before(task, test))
                    override fun testFinished(test: Description) {
                        check(events.after(task, test, true))
                        xml.add("""<testcase classname="${test.className}" name="${test.methodName}"/>""")
                    }
                })
                val run = if (filtered) request.filterWith(root.children.first().children.single()) else request
                val result = junit.run(run)
                check(result.wasSuccessful() && result.runCount == if (filtered) 1 else 2)
                Files.writeString(
                    output.resolve("TEST-sample.xml"),
                    """<testsuite tests="${xml.size}" skipped="0" failures="0" errors="0">
                       ${xml.joinToString("")}</testsuite>""",
                )
                check(events.finish(task, ProducerSwitch.Outcome.FRESH) == !filtered)
                val definition = LedgerEligibility.Definition(
                    key.pocket, setOf("JVM"), module = key.module, tests = listOf(key.test),
                    producers = mapOf(key.test to setOf(":a:test")),
                )
                val row = LedgerEligibility.Row(key.pocket, "done")
                var credited = false
                check(events.complete(result.wasSuccessful(), {
                    ProducerSwitch.Inputs(listOf(listOf(definition)), listOf(row))
                }) { credited = true } == !filtered)
                check(credited == !filtered)
            }
        }
    }
}
