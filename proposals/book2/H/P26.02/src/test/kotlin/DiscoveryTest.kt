import java.nio.file.Files
import org.junit.Assume.assumeTrue
import org.junit.Ignore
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

    class Assumed {
        @Test fun item() = assumeTrue(false)
    }

    class Ignored {
        @Ignore @Test fun item() { error("ignored") }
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
        verify(Cases::class.java, filtered = false, credit = true)
        verify(Cases::class.java, filtered = true, credit = false)
    }

    @Test fun ignoredCaseCannotEarnCredit() = verify(Ignored::class.java, false, false)

    @Test fun assumptionCannotEarnCreditEvenWithPassingXml() = verify(Assumed::class.java, false, false)

    private fun verify(type: Class<*>, filtered: Boolean, credit: Boolean) {
        val request = Request.aClass(type)
        val root = request.runner.description
        val cases = discover(root)
        if (type == Cases::class.java) check(cases.map { it.second } == listOf("item[case-1]", "item[case-2]"))
        val task = Any()
        val key = TestEvents.Requirement("sample", ":a", type.name)
        val events = TestEvents(
            ProducerSwitch(), temp.root.toPath(), listOf(task to cases), { ":a:test" },
            Description::getClassName, Description::getMethodName, listOf(key to listOf(task)),
        )
        events.use {
            val output = checkNotNull(events.start(task))
            val xml = mutableListOf<String>()
            val junit = JUnitCore()
            junit.addListener(JUnitProducer(task, events))
            junit.addListener(object : RunListener() {
                override fun testFinished(test: Description) {
                    xml.add("""<testcase classname="${test.className}" name="${test.methodName}"/>""")
                }
            })
            val run = if (filtered) request.filterWith(root.children.first().children.single()) else request
            val result = junit.run(run)
            check(result.wasSuccessful())
            check(result.ignoreCount == if (type == Ignored::class.java) 1 else 0)
            check(result.assumptionFailureCount == if (type == Assumed::class.java) 1 else 0)
            check(result.runCount + result.ignoreCount == if (filtered) 1 else cases.size)
            Files.writeString(
                output.resolve("TEST-sample.xml"),
                """<testsuite tests="${xml.size}" skipped="0" failures="0" errors="0">
                   ${xml.joinToString("")}</testsuite>""",
            )
            check(events.finish(task, ProducerSwitch.Outcome.FRESH) == credit)
            val definition = LedgerEligibility.Definition(
                key.pocket, setOf("JVM"), module = key.module, tests = listOf(key.test),
                producers = mapOf(key.test to setOf(":a:test")),
            )
            val row = LedgerEligibility.Row(key.pocket, "done")
            var credited = false
            check(events.complete(result.wasSuccessful(), {
                ProducerSwitch.Inputs(listOf(listOf(definition)), listOf(row))
            }) { credited = true } == credit)
            check(credited == credit)
        }
    }

    @RunWith(Parameterized::class)
    class Label(private val value: String) {
        companion object {
            @JvmStatic @Parameterized.Parameters(name = "{0}")
            fun inputs() = listOf("left & <right>", "a\tb", "a b", "quoted \"item\"")
        }
        @Test fun visible() = check(value.isNotBlank())
    }

    @Test fun runExistingSuiteAndEscapedLabelsThroughTwoIndependentProducers() {
        val tasks = listOf(":tools:checkFirst", ":tools:checkSecond")
        val requests = tasks.map { Request.classes(LivePlanTest::class.java, Label::class.java) }
        val tests = listOf(LivePlanTest::class.java.name, Label::class.java.name)
        val inventory = tasks.zip(requests.map { discover(it.runner.description) })
        check(inventory.all { (_, cases) -> cases.count { it.first == tests.first() } == 5 && cases.size == 9 })
        val plan = tests.map { TestEvents.Requirement("sample", ":tools", it) to tasks }
        TestEvents(
            ProducerSwitch(), temp.root.toPath(), inventory, { it },
            Description::getClassName, Description::getMethodName, plan,
        ).use { events ->
            for ((task, request) in tasks.zip(requests)) check(runJUnitTask(task, events, request))
            val item = LedgerEligibility.Definition(
                "sample", setOf("JVM"), module = ":tools", tests = tests,
                producers = tests.associateWith { tasks.toSet() },
            )
            val rows = listOf(LedgerEligibility.Row("sample", "done"))
            var calls = 0
            check(events.complete(true, { ProducerSwitch.Inputs(listOf(listOf(item)), rows) }) { calls++ })
            check(calls == 1)
        }
    }

    @Test fun runnerCannotPublishAnAssumedOrPartialRequest() {
        for (type in listOf(Assumed::class.java, Ignored::class.java, Cases::class.java)) {
            val task = Any()
            val request = Request.aClass(type)
            val root = request.runner.description
            TestEvents(
                ProducerSwitch(), temp.root.toPath(), listOf(task to discover(root)), { ":tools:test" },
                Description::getClassName, Description::getMethodName,
            ).use { events ->
                val run = if (type == Cases::class.java) request.filterWith(root.children.first().children.single())
                    else request
                check(!runJUnitTask(task, events, run))
                check(!events.complete(true, { error("inputs") }) { error("credit") })
            }
        }
    }
}
