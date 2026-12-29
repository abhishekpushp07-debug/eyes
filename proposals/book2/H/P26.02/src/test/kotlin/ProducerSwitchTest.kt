import ProducerSwitch.Outcome
import ProducerSwitch.Inputs
import ProducerSwitch.Leaf
import ProducerSwitch.Producer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import org.junit.Test

class ProducerSwitchTest {
    private data class Task(val name: String)
    private val gate = ProducerSwitch()
    private val report = listOf(Leaf("one", true))
    private val inputs = {
        Inputs(listOf(listOf(LedgerEligibility.Definition("tool", setOf("BUILD")))),
            listOf(LedgerEligibility.Row("tool", "done")))
    }
    private val debug = Task("test")
    private val release = debug.copy()
    private val tasks = listOf(
        Producer(":m:debug", debug, listOf("one")),
        Producer(":m:release", release, listOf("one"))
    )

    private fun started() = gate.open(tasks).also { run ->
        for (producer in tasks) {
            check(run.beforeRead(producer.task, producer.path))
            check(run.result(producer.task, producer.path, "one", true))
        }
    }

    private fun ready() = started().also { run ->
        tasks.forEach { check(run.drained(it.task, it.path, Outcome.FRESH, report)) }
    }

    @Test fun eachClosedReportMustEqualItsOwnCallbacks() {
        val ok = Leaf("one", true)
        for (bad in listOf(emptyList(), listOf(ok, ok), listOf(ok.copy(passed = false)),
            listOf(Leaf("other", true)), listOf(ok, Leaf("other", true)))) {
            val run = started()
            check(run.drained(debug, ":m:debug", Outcome.FRESH, report))
            check(!run.drained(release, ":m:release", Outcome.FRESH, bad))
            check(!run.drained(release, ":m:release", Outcome.FRESH, report))
            check(!run.consume(inputs) { error("report mismatch") })
        }
    }

    @Test fun parameterBindingsMayFinishInAnotherOrder() {
        val ids = listOf("Suite.test[0]", "Suite.test[1]")
        val run = gate.open(listOf(Producer(":m", debug, ids)))
        check(run.beforeRead(debug, ":m"))
        ids.forEach { check(run.result(debug, ":m", it, true)) }
        check(run.drained(debug, ":m", Outcome.FRESH, ids.reversed().map { Leaf(it, true) }))
        check(run.consume(inputs) { check(it.single().id == "tool") })
    }

    @Test fun invalidLedgerRetiresSelectionBeforeEffect() {
        val run = ready()
        val failure = runCatching {
            run.consume({ Inputs(inputs().books, listOf(LedgerEligibility.Row("tool", "pending-live"))) }) {
                error("invalid row")
            }
        }.exceptionOrNull()
        check(failure is IllegalArgumentException && failure.message.orEmpty().contains("tool"))
        check(!run.consume(inputs) { error("retry") })
    }

    @Test fun withdrawalSkipsInputReadAndValidatedRowsAreDetached() {
        val stale = ready()
        gate.edit {}
        check(!stale.consume({ error("stale read") }) { error("stale effect") })
        val mutable = inputs().rows.toMutableList()
        check(ready().consume({ Inputs(inputs().books, mutable) }) { verified ->
            mutable.clear()
            check(verified.single().id == "tool")
        })
    }

    @Test fun missingCaseAndInventoryMutation() {
        val cases = mutableListOf("a", "b")
        val run = gate.open(listOf(Producer(":m", debug, cases)))
        cases.clear()
        check(run.beforeRead(debug, ":m"))
        check(run.result(debug, ":m", "a", true))
        check(!run.drained(debug, ":m", Outcome.FRESH, report))
        check(!run.consume(inputs) { error("missing b") })
    }

    @Test fun rejectInvalidInventoryBeforeRead() {
        for (invalid in listOf(emptyList(), listOf(""), listOf("a", "a"))) {
            check(runCatching { gate.open(listOf(Producer(":m", debug, invalid))) }.isFailure)
        }
        check(runCatching { gate.open(tasks + Producer(":n", debug, listOf("a"))) }.isFailure)
        check(runCatching { gate.open(tasks + Producer(":m:debug", Any(), listOf("a"))) }.isFailure)
        check(ready().consume(inputs) {})
    }

    @Test fun outOfOrderOrBadResultsRetireTheBuild() {
        val path = ":m:debug"
        check(!gate.open(tasks).result(debug, path, "one", true))
        check(!gate.open(tasks).drained(debug, path, Outcome.FRESH, report))
        check(!started().beforeRead(debug, path))
        check(!started().result(debug, path, "one", true))
        check(!started().result(release, ":m:release", "extra", true))
        val failed = gate.open(tasks)
        check(failed.beforeRead(debug, path))
        check(!failed.result(debug, path, "one", false))
        check(!failed.consume(inputs) { error("failed") })
    }

    @Test fun noCacheOrPartialExecution() {
        for (outcome in Outcome.entries.filterNot { it == Outcome.FRESH }) {
            val run = started()
            check(run.drained(debug, ":m:debug", Outcome.FRESH, report))
            check(!run.drained(release, ":m:release", outcome, report))
            check(!run.consume(inputs) { error("stale") })
        }
    }

    @Test fun withdrawalDuringCollectionAndAfterFinalDrain() {
        val run = gate.open(tasks)
        check(run.beforeRead(debug, ":m:debug"))
        gate.edit {}
        val next = ready()
        check(!run.result(debug, ":m:debug", "one", true))
        check(!next.result(debug, ":m:debug", "one", true))
        check(!next.consume(inputs) { error("late event") })
    }

    @Test fun bothActualTasksRequired() {
        val run = started()
        check(run.drained(debug, ":m:debug", Outcome.FRESH, report))
        check(!run.consume(inputs) { error("prefix") })
        check(run.drained(release, ":m:release", Outcome.FRESH, report))
        check(run.consume(inputs) {})
        check(!run.consume(inputs) { error("replay") })
    }

    @Test fun rejectForeignWrongFailedOrDuplicate() {
        for ((task, path, pass) in listOf(
            Triple(debug.copy(), ":m:debug", true), Triple(debug, ":m:release", true),
            Triple(debug, ":m:debug", false), Triple(release, ":m:release", true)
        )) {
            val run = started()
            check(run.drained(release, ":m:release", Outcome.FRESH, report))
            check(!run.drained(task, path, if (pass) Outcome.FRESH else Outcome.FAILED, report))
            check(!run.drained(debug, ":m:debug", Outcome.FRESH, report))
            check(!run.consume(inputs) { error("poisoned") })
        }
    }

    @Test fun withdrawalBeforeAndAfterSwitch() {
        val old = gate.open(tasks)
        gate.edit {}
        val current = ready()
        check(!old.drained(debug, ":m:debug", Outcome.FRESH, report))
        old.cancel()
        check(current.consume(inputs) {})
        val stale = ready()
        check(runCatching { gate.edit { error("write failed") } }.isFailure)
        check(!stale.consume(inputs) { error("restored bytes") })
    }

    @Test fun supervisorShutdownIsTerminal() {
        val run = ready()
        gate.close()
        check(!run.consume(inputs) { error("lost owner") })
        check(runCatching { gate.open(tasks) }.isFailure)
    }

    @Test fun noReentryOrReplayOnThrow() {
        val run = ready()
        var entered = false
        check(runCatching {
            run.consume(inputs) {
                entered = true
                gate.edit { error("nested write") }
            }
        }.exceptionOrNull()?.message == "Nested checkout operation")
        check(entered && !run.consume(inputs) { error("replay") })
    }

    @Test(timeout = 8000) fun queuedEditCannotInterleaveWithEffect() {
        val run = ready()
        val started = CountDownLatch(1)
        val order = mutableListOf<String>()
        val edit = FutureTask {
            started.countDown()
            gate.edit { order.add("edit") }
        }
        val thread = Thread(edit).apply { isDaemon = true }
        check(run.consume(inputs) {
            thread.start()
            check(started.await(2, TimeUnit.SECONDS))
            val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (thread.state != Thread.State.WAITING && System.nanoTime() < until) Thread.yield()
            check(thread.state == Thread.State.WAITING)
            order.add("effect")
        })
        edit.get(2, TimeUnit.SECONDS)
        check(order == listOf("effect", "edit"))
    }
}
