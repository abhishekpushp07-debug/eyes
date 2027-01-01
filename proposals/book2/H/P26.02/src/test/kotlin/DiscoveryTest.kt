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
            val suite = """<testsuite tests="${xml.size}" skipped="0" failures="0" errors="0">
                   ${xml.joinToString("")}</testsuite>"""
            if (result.ignoreCount + result.assumptionFailureCount > 0) {
                // The listener retired the writer. A late external report must not revive it.
                Files.writeString(output.resolve("TEST-sample.xml"), suite)
                check(runCatching { events.writeReport(task) { error("retired writer") } }
                    .exceptionOrNull() is IllegalArgumentException)
            } else {
                events.writeReport(task) { it.write(suite.toByteArray()) }
            }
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

    @Test fun missingOrReplacedTaskStopsBeforeAnyDiscovery() {
        data class Task(val path: String)
        val first = Task(":tools:first")
        val second = Task(":tools:second")
        val key = TestEvents.Requirement("P26.02", ":tools", Cases::class.java.name)
        val plan = listOf(key to listOf(first, second))
        var reads = 0
        fun inventory(tasks: List<Task>) = discoverInventory(tasks, plan) {
            reads++
            discover(Request.aClass(Cases::class.java).runner.description)
        }
        for (graph in listOf(listOf(first), listOf(first, second.copy()))) {
            val failure = runCatching { inventory(graph) }.exceptionOrNull()
            check(failure is IllegalArgumentException && "P26.02" in failure.message.orEmpty())
            check(reads == 0)
        }
        val duplicate = runCatching {
            discoverInventory(listOf(first, second), plan + (key to listOf(first))) {
                reads++
                emptyList()
            }
        }.exceptionOrNull()
        check(duplicate is IllegalArgumentException && "duplicate producer" in duplicate.message.orEmpty())
        check(reads == 0)
        val result = inventory(listOf(second, first))
        check(reads == 2 && result.first().first === second && result.all { it.second.size == 2 })
    }

    @Test fun discoveryCannotDropARequiredVariantBeforeRegistration() {
        val tasks = listOf(":tools:first", ":tools:second")
        val producers = tasks.toMutableList()
        val key = TestEvents.Requirement("P26.02", ":tools", "Required")
        val plan = mutableListOf(key to producers)
        val error = runCatching {
            enrollTests(
                ProducerSwitch(), temp.root.toPath(), tasks, plan, { it },
                Description::getClassName, Description::getMethodName,
            ) { task ->
                producers.remove(tasks.last())
                plan.clear()
                listOf((if (task == tasks.first()) "Required" else "Other") to "example")
            }.close()
        }.exceptionOrNull()
        check(error is IllegalArgumentException && "P26.02" in error.message.orEmpty())
    }

    @Test fun discoveryCannotMoveAnotherProducerEvenIfItsRunnerWouldRestoreIt() {
        class Task(var path: String)
        val first = Task(":tools:debug")
        val second = Task(":tools:release")
        val tasks = listOf(first, second)
        val key = TestEvents.Requirement("P26.02", ":tools", "Required")
        for ((source, changed) in listOf(first to first, first to second, second to first)) {
            var calls = 0
            val original = changed.path
            val failure = runCatching {
                enrollTests(
                    ProducerSwitch(), temp.root.toPath(), tasks, listOf(key to tasks), { it.path },
                    Description::getClassName, Description::getMethodName,
                ) { task ->
                    calls++
                    if (task === source) changed.path = ":tools:replacement"
                    if (task === second && changed === second) changed.path = original
                    listOf("Required" to "sample")
                }.close()
            }.exceptionOrNull()
            check(failure is IllegalArgumentException && original in failure.message.orEmpty())
            check(calls == if (source === first) 1 else 2)
            changed.path = original
        }
    }

    @Test fun runExistingSuiteAndEscapedLabelsThroughTwoIndependentProducers() {
        val tasks = listOf(":tools:checkFirst", ":tools:checkSecond")
        val tests = listOf(LivePlanTest::class.java.name, Label::class.java.name)
        val plan = tests.map { TestEvents.Requirement("P26.01", ":tools", it) to tasks }
        val docs = temp.newFolder().toPath()
        val ids = listOf("P25.25", "P26.01")
        for ((i, id) in ids.withIndex()) {
            val book = Files.createDirectory(docs.resolve("book${i + 1}"))
            Files.writeString(book.resolve("pockets.json"), """["$id"]""")
        }
        Files.writeString(docs.resolve("ledger.csv"), "id,status,commit,date,checks,notes\n" +
            ids.joinToString("\n") { "$it,done,,,ok," })
        // Run the full checkout first so its fresh reports exist when the second variant goes missing.
        for (count in listOf(2, 1)) {
            var reads = 0
            var effects = 0
            check(CheckoutBuild.run(temp.root.toPath()) { owner, scratch ->
                val classes = listOf(LivePlanTest::class.java, Label::class.java)
                val roster = listOf(
                    "consumeReadsBothSectionsAtSelection", "acceptsAdditionalPlannedSectionsAndWindowsLines",
                    "duplicateOrEmptySectionCannotBorrowInstructions", "hiddenContentIsNotAnInstruction",
                    "examplesAndCommentsAreNotSteps",
                ).map { tests.first() to it } + listOf("left & <right>", "a\tb", "a b", "quoted \"item\"").map {
                    tests.last() to "visible[$it]"
                }
                val expected = tasks.map { it to roster }
                JUnitTasks.classTasks(owner, scratch, tasks, plan, { it }, classes, expected).use { events ->
                    for (task in tasks.take(count)) check(events.run(task))
                    val files = scratch.toFile().walkTopDown().filter { it.extension == "xml" }.toList()
                    val sizes = files.map { "<testcase ".toRegex().findAll(it.readText()).count() }
                    check(sizes.sorted() == List(count) { 4 } + List(count) { 5 })
                    val credited = events.completeBooks(true, docs, { index ->
                        val id = Files.readString(index).removeSurrounding("[\"", "\"]")
                        val second = id == ids.last()
                        reads++
                        listOf(mapOf(
                            "id" to id, "module" to ":tools", "deps" to if (second) ids.take(1) else emptyList(),
                            "tests" to if (second) tests else emptyList(),
                            "checks" to listOf(mapOf("kind" to if (second) "JVM" else "BUILD")),
                        ))
                    }) { rows ->
                        check(rows.map { it.id } == ids)
                        effects++
                    }
                    check(credited == (count == tasks.size))
                }
            })
            check(effects == count - 1 && reads == 2 * effects)
        }
    }

    @Test fun sharedClassSelectionStartsFreshAfterAPartialRun() {
        val task = Any()
        val type = Cases::class.java
        val retained = Request.aClass(type).runner
        val one = retained.description.children.first().children.single()
        org.junit.runner.manipulation.Filter.matchMethodDescription(one).apply(retained)
        check(discover(retained.description).size == 1)
        val scratch = temp.newFolder().toPath()
        JUnitTasks.classTasks(
            ProducerSwitch(), scratch, listOf(task), emptyList(), { ":tools:test" }, listOf(type),
            listOf(task to fullCases),
        ).use { batch ->
            check(batch.run(task))
            val xml = scratch.toFile().walkTopDown().single { it.extension == "xml" }.readText()
            check("item[case-1]" in xml && "item[case-2]" in xml)
        }
    }

    private val fullCases = listOf("item[case-1]", "item[case-2]").map { Cases::class.java.name to it }

    @Test fun sharedClassesCannotSilentlyDropAnExpectedParameter() {
        val tasks = listOf(":tools:hub", ":tools:solo")
        val expected = tasks.map { it to fullCases.toMutableList() }
        // A supervisor expects three inputs on solo. The current provider only yields two.
        expected.last().second.add(Cases::class.java.name to "item[case-3]")
        val failure = runCatching {
            JUnitTasks.classTasks(
                ProducerSwitch(), temp.root.toPath(), tasks, emptyList(),
                { task ->
                    if (task === tasks.first()) expected.last().second.clear()
                    task
                },
                listOf(Cases::class.java), expected,
            ).close()
        }.exceptionOrNull()
        check(failure?.message == "Unexpected JUnit cases")
        check(temp.root.listFiles()!!.isEmpty())
    }

    @Test fun oppositeFiltersCannotPoolCasesAcrossVariants() {
        val tasks = listOf(":tools:hub", ":tools:solo")
        val selected = tasks.mapIndexed { index, task ->
            val runner = Request.aClass(Cases::class.java).runner
            val leaf = runner.description.children[index].children.single()
            org.junit.runner.manipulation.Filter.matchMethodDescription(leaf).apply(runner)
            task to runner
        }
        val expected = tasks.map { it to fullCases.toMutableList() }
        val result = runCatching {
            JUnitTasks(ProducerSwitch(), temp.root.toPath(), tasks, emptyList(), { it }, selected, expected) { task ->
                expected.first().second.removeLast()
                Request.runner(selected.single { it.first == task }.second)
            }.close()
        }
        check(result.exceptionOrNull()?.message == "Unexpected JUnit cases")
        check(temp.root.listFiles()!!.isEmpty())
    }

    @Test fun runnerCannotPublishAnAssumedOrPartialRequest() {
        for (type in listOf(Assumed::class.java, Ignored::class.java, Cases::class.java)) {
            val task = Any()
            val request = Request.aClass(type)
            val runner = request.runner
            JUnitTasks(
                ProducerSwitch(), temp.root.toPath(), listOf(task), emptyList(), { ":tools:test" },
                listOf(task to runner),
                listOf(task to if (type == Cases::class.java) fullCases else listOf(type.name to "item")),
            ) { Request.runner(runner) }.use { batch ->
                if (type == Cases::class.java) {
                    val leaf = runner.description.children.first().children.single()
                    org.junit.runner.manipulation.Filter.matchMethodDescription(leaf).apply(runner)
                }
                check(!batch.run(task))
                check(!batch.completeBooks(true, temp.root.toPath(), { error("inputs") }) { error("credit") })
            }
        }
    }

    @Test fun executionUsesTheExactRunnerDiscoveredForThisInvocation() {
        val task = Any()
        val ran = mutableListOf<String>()
        fun variant(label: String) = object : org.junit.runner.Runner() {
            private val leaf = Description.createTestDescription("Common", "check")
            override fun getDescription() = leaf
            override fun run(notifier: org.junit.runner.notification.RunNotifier) {
                notifier.fireTestStarted(leaf)
                ran.add(label)
                notifier.fireTestFinished(leaf)
            }
        }
        val hub = variant("hub")
        val solo = variant("solo")
        var selected = hub
        val request = object : Request() {
            override fun getRunner() = selected
        }
        for (runner in listOf(hub, solo)) {
            selected = runner
            JUnitTasks(
                ProducerSwitch(), temp.root.toPath(), listOf(task), emptyList(), { ":app:testDebugUnitTest" },
                listOf(task to runner), listOf(task to listOf("Common" to "check")),
            ) { request }.use { batch ->
                selected = if (runner === hub) solo else hub
                check(batch.run(task))
            }
        }
        check(ran == listOf("hub", "solo"))
    }

    @Test fun staleHubCannotEnrollAsSoloAtTheSamePath() {
        data class Task(val path: String)
        val hub = Task(":app:testDebugUnitTest")
        val solo = hub.copy()
        val stale = Request.aClass(Cases::class.java).runner
        val current = Request.aClass(Cases::class.java).runner
        check(discover(stale.description) == discover(current.description))
        val expected = mutableListOf(solo to current)
        fun enroll(request: Request) = JUnitTasks(
            ProducerSwitch(), temp.root.toPath(), listOf(solo), emptyList(), { it.path }, expected,
            listOf(solo to fullCases),
        ) {
            expected.clear()
            request
        }
        val wrong = runCatching { enroll(Request.runner(stale)).close() }
        check(wrong.exceptionOrNull()?.message == "Unexpected JUnit runner")
        for (selection in listOf(emptyList(), listOf(hub to current), listOf(solo to current, hub to stale))) {
            expected.clear()
            expected.addAll(selection)
            val rejected = runCatching { enroll(Request.runner(current)).close() }
            check(rejected.exceptionOrNull()?.message == "Wrong JUnit task selection")
        }
        expected.clear()
        expected.add(solo to current)
        enroll(Request.runner(current)).use { check(it.run(solo)) }
    }

    @Test fun twoTasksCannotClaimOneRunner() {
        val runner = Request.aClass(Cases::class.java).runner
        val result = runCatching {
            JUnitTasks(
                ProducerSwitch(), temp.root.toPath(), listOf(":tools:a", ":tools:b"), emptyList(), { it },
                listOf(":tools:a" to runner, ":tools:b" to runner), emptyList(),
            ) { Request.runner(runner) }.close()
        }
        check(result.exceptionOrNull()?.message == "Shared JUnit runner")
    }

    @Test fun localWriterMustRecognizeItsOwnOutputBeforeFirstDrain() {
        val task = Any()
        val request = Request.aClass(Cases::class.java)
        for (mutation in listOf("append", "move", "recreate")) {
            val scratch = temp.newFolder().toPath()
            var changed = false
            fun taskPath(): String {
                // The task path is sampled at finish, after writing and before the first XML scan.
                val report = scratch.toFile().walkTopDown().firstOrNull { it.name == "TEST-0.xml" }
                if (!changed && report != null && report.length() > 0) {
                    val bytes = report.readBytes()
                    when (mutation) {
                        "move" -> {
                            val prior = Files.write(temp.newFile().toPath(), bytes)
                            Files.move(prior, report.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                        }
                        "recreate" -> {
                            Files.delete(report.toPath())
                            report.writeBytes(bytes)
                        }
                        else -> report.writeBytes(bytes + "\n".toByteArray())
                    }
                    changed = true
                }
                return ":tools:test"
            }
            JUnitTasks(
                ProducerSwitch(), scratch, listOf(task), emptyList(), { taskPath() },
                listOf(task to request.runner), listOf(task to fullCases),
            ) { request }.use { batch ->
                val finished = batch.run(task)
                check(changed)
                check(!finished) { "Accepted substituted output, mutation=$mutation" }
                check(!batch.completeBooks(true, scratch, { error("read") }) { error("credit") })
            }
        }
    }
}
