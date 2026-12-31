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
    private val key = TestEvents.Requirement("second", ":a", "Check")
    private fun listen(plan: List<Pair<TestEvents.Requirement, List<Task>>> = emptyList()) = TestEvents(
        owner, temp.root.toPath(), listOf(task to listOf("sample.Check" to "item[1]")),
        Task::path, Leaf::className, Leaf::name, plan,
    )

    private fun completeTask(events: TestEvents<Task, Leaf>, task: Task = this.task, leaf: Leaf = this.leaf) {
        checkNotNull(events.start(task))
        check(events.before(task, leaf) && events.after(task, leaf, true))
        events.writeReport(task) { stream ->
            stream.write(
                """<testsuite tests="1" skipped="0" failures="0" errors="0">
                <testcase classname="${leaf.className}" name="item[1]"/></testsuite>""".toByteArray()
            )
        }
        check(events.finish(task, ProducerSwitch.Outcome.FRESH))
    }

    @Test fun moduleAndParameterReachTheLedgerThroughXmlAndEvents() {
        listen().use { events ->
            completeTask(events)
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

    @Test fun lateVariantChangeCannotReadOrCreditEvenAfterSuccessfulXml() {
        listen().use { events ->
            completeTask(events)
            task.path = ":a:release"
            val failure = runCatching { events.complete(true, { error("read") }) { error("credit") } }
            check(failure.exceptionOrNull() is IllegalArgumentException)
            task.path = ":a:test"
            check(!events.complete(true, { error("retry") }) { error("credit") })
        }
        listen().use { checkNotNull(it.start(task)) }
    }

    @Test fun finalPathLookupCannotChangeTheCreditedReport() {
        var read = false
        var effects = 0
        val inventory = listOf(task to listOf("sample.Check" to "item[1]"))
        TestEvents(owner, temp.root.toPath(), inventory, { selected ->
            if (read) temp.root.walk().single { it.extension == "xml" }.appendText(" ")
            selected.path
        }, Leaf::className, Leaf::name).use { events ->
            completeTask(events)
            val definition = LedgerEligibility.Definition("item", setOf("JVM"), module = ":a", tests = listOf("Check"))
            val failure = runCatching {
                events.complete(true, {
                    read = true
                    ProducerSwitch.Inputs(listOf(listOf(definition)), listOf(LedgerEligibility.Row("item", "done")))
                }) { effects++ }
            }.exceptionOrNull()
            check(failure is IllegalStateException && failure.message == "Test reports changed during ledger validation")
            check(!events.complete(true, { error("retry") }) { effects++ })
            check(effects == 0)
        }
    }

    @Test fun changedProducerDuringInputReadCannotReachEffect() {
        listen().use { events ->
            completeTask(events)
            val definition = LedgerEligibility.Definition("item", setOf("JVM"), module = ":a", tests = listOf("Check"))
            val failure = runCatching {
                events.complete(true, {
                    task.path = ":a:release"
                    ProducerSwitch.Inputs(listOf(listOf(definition)), listOf(LedgerEligibility.Row("item", "done")))
                }) { error("credit") }
            }
            check(failure.exceptionOrNull() is IllegalArgumentException)
            check(!events.complete(true, { error("retry") }) { error("credit") })
        }
    }

    private fun bind(
        planned: List<Task>,
        requirement: TestEvents.Requirement = key,
        variant: Pair<Task, Leaf>? = null,
        indexed: List<String> = listOf("Check"),
    ): Boolean {
        val docs = temp.newFolder().toPath()
        Files.writeString(docs.resolve("ledger.csv"),
            "id,status,commit,date,checks,notes\nfirst,done,,,ok,\nsecond,done,,,ok,")
        for (book in listOf("book1", "book2")) {
            Files.createFile(Files.createDirectory(docs.resolve(book)).resolve("pockets.json"))
        }
        val tasks = planned.toMutableList()
        val plan = mutableListOf<Pair<TestEvents.Requirement, List<Task>>>()
        val inventory = mutableListOf(task to listOf("sample.Check" to "item[1]"))
        if (variant != null) {
            val (other, test) = variant
            inventory.add(other to listOf(requireNotNull(test.className) to test.name))
            plan.add(requirement.copy() to listOf(other))
        }
        plan.add(requirement to tasks)
        val registration = runCatching {
            TestEvents(owner, temp.root.toPath(), inventory, Task::path, Leaf::className, Leaf::name, plan)
        }
        if (registration.isFailure) {
            val failure = registration.exceptionOrNull()
            check(failure is IllegalArgumentException && "second" in failure.message.orEmpty())
            listen().use { checkNotNull(it.start(task)) }
            return false
        }
        registration.getOrThrow().use { events ->
            completeTask(events)
            if (variant != null) completeTask(events, variant.first, variant.second)
            tasks.clear()
            plan.clear()
            plan.add(key to listOf(task))
            var credited = false
            val outcome = runCatching {
                events.completeBooks(true, docs, { file ->
                    val first = file.parent.fileName.toString() == "book1"
                    listOf(mapOf(
                        "id" to if (first) "first" else "second", "module" to ":a",
                        "checks" to listOf(mapOf("kind" to if (first) "DOC" else "JVM")),
                        "deps" to if (first) emptyList() else listOf("first"),
                        "tests" to if (first) emptyList() else indexed,
                    ))
                }) { credited = it.map { row -> row.id } == listOf("first", "second") }
            }
            if (outcome.isFailure) {
                val error = outcome.exceptionOrNull()
                check(error is IllegalArgumentException && "second" in error.message.orEmpty() && !credited)
            } else check(outcome.getOrThrow() && credited)
            check(!events.complete(true, { error("retry") }) { error("credit") })
            return credited
        }
    }

    @Test fun creditedPocketCannotDropAPlannedSuiteFromTheIndex() {
        check(!bind(listOf(task), indexed = emptyList()))
    }

    @Test fun laterVariantCannotEraseAnEarlierRequirement() {
        val release = Task(":a:release")
        check(bind(listOf(task), variant = release to Leaf("sample.Check", "item[1]")))
        check(!bind(listOf(task), variant = release to Leaf("sample.Other", "item[1]")))
        check(!bind(listOf(task), variant = release to Leaf("other.Check", "item[1]")))
    }

    @Test fun rejectMisboundDiscoveryBeforeOpeningCheckout() {
        val release = Task(":a:release")
        val cases = listOf("sample.Check" to "one", "sample.Check" to "two")
        for ((requirement, classes) in listOf(
            key.copy(module = ":other") to cases,
            key to listOf("sample.Other" to "one"),
            key to listOf("other.Check" to "one"),
            key to cases + ("other.Check" to "one"),
        )) {
            val failure = runCatching {
                TestEvents(
                    owner, temp.root.toPath(), listOf(task to cases, release to classes),
                    Task::path, Leaf::className, Leaf::name,
                    listOf(requirement to listOf(task), requirement to listOf(release)),
                ).close()
            }.exceptionOrNull()
            check(failure is IllegalArgumentException && "second" in failure.message.orEmpty())
            listen(listOf(key to listOf(task))).use { checkNotNull(it.start(task)) }
        }
    }

    @Test fun duplicateProducerAcrossContributionsFailsBeforeCheckoutReservation() {
        val entry = key to listOf(task)
        check(runCatching { listen(listOf(entry, entry)) }.exceptionOrNull() is IllegalArgumentException)
        listen().use { checkNotNull(it.start(task)) }
    }

    @Test fun plannedInstanceMustOwnTheDrainedEvents() {
        check(bind(listOf(task)))
        check(!bind(listOf(task.copy())))
    }

    @Test fun postRunPlanChangesCannotRedirectCredit() {
        check(bind(listOf(task)))
        check(!bind(listOf(task), key.copy(module = ":other")))
        check(!bind(listOf(task), key.copy(pocket = "first")))
        check(!bind(listOf(task), key.copy(test = "OtherCheck")))
    }

    @Test fun emptyRegistrationFailsBeforeReservingTheCheckout() {
        check(!bind(emptyList()))
    }

    @Test fun cannotCollapseDuplicateOrForeignTasksIntoOnePath() {
        check(!bind(listOf(task, task)))
        check(!bind(listOf(task, task.copy())))
    }

    @Test fun directInputsCannotReplaceTheRegisteredProducerPlan() {
        for (binding in listOf(emptyMap(), mapOf("Check" to setOf(":a:test")))) {
            listen(listOf(key to listOf(task))).use { events ->
                completeTask(events)
                val definition = LedgerEligibility.Definition(
                    "second", setOf("JVM"), module = ":a", tests = listOf("Check"), producers = binding,
                )
                val row = LedgerEligibility.Row("second", "done")
                val outcome = runCatching {
                    events.complete(true, { ProducerSwitch.Inputs(listOf(listOf(definition)), listOf(row)) }) {
                        check(binding.isNotEmpty())
                    }
                }
                if (binding.isEmpty()) {
                    val failure = outcome.exceptionOrNull()
                    check(failure is IllegalArgumentException && "second" in failure.message.orEmpty())
                } else check(outcome.getOrThrow())
                check(!events.complete(true, { error("retry") }) { error("credit") })
            }
        }
    }
}
