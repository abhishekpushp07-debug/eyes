import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import org.junit.Test

class ProducerSwitchTest {
    private data class Task(val name: String)
    private val gate = ProducerSwitch()
    private val debug = Task("test")
    private val release = debug.copy()
    private val tasks = listOf(":m:debug" to debug, ":m:release" to release)
    private fun ready() = gate.open(tasks).also { run ->
        tasks.forEach { (path, task) -> check(run.drained(task, path, true)) }
    }

    @Test fun bothActualTasksRequired() {
        val run = gate.open(tasks)
        check(run.drained(debug, ":m:debug", true))
        check(!run.consume { error("prefix") })
        check(run.drained(release, ":m:release", true))
        check(run.consume {})
        check(!run.consume { error("replay") })
    }

    @Test fun rejectForeignWrongFailedOrDuplicate() {
        for ((task, path, pass) in listOf(
            Triple(debug.copy(), ":m:debug", true), Triple(debug, ":m:release", true),
            Triple(debug, ":m:debug", false), Triple(release, ":m:release", true)
        )) {
            val run = gate.open(tasks)
            check(run.drained(release, ":m:release", true))
            check(!run.drained(task, path, pass))
            check(!run.drained(debug, ":m:debug", true))
            check(!run.consume { error("poisoned") })
        }
    }

    @Test fun withdrawalBeforeAndAfterSwitch() {
        val old = gate.open(tasks)
        gate.edit {}
        val current = ready()
        check(!old.drained(debug, ":m:debug", true))
        old.cancel()
        check(current.consume {})
        val stale = ready()
        check(runCatching { gate.edit { error("write failed") } }.isFailure)
        check(!stale.consume { error("restored bytes") })
    }

    @Test fun supervisorShutdownIsTerminal() {
        val run = ready()
        gate.close()
        check(!run.consume { error("lost owner") })
        check(runCatching { gate.open(tasks) }.isFailure)
    }

    @Test fun noReentryOrReplayOnThrow() {
        val run = ready()
        var entered = false
        check(runCatching {
            run.consume {
                entered = true
                gate.edit { error("nested write") }
            }
        }.exceptionOrNull()?.message == "Nested checkout operation")
        check(entered && !run.consume { error("replay") })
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
        check(run.consume {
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
