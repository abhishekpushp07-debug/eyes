import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CheckoutBuildTest {
    @get:Rule val temp = TemporaryFolder()
    private val root get() = temp.root.toPath()

    private fun child(mode: String) = ProcessBuilder(
        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        "-cp", System.getProperty("java.class.path"), CheckoutProbe::class.java.name, mode, root.toString(),
    ).redirectError(ProcessBuilder.Redirect.INHERIT).start().run {
        try {
            check(waitFor(15, TimeUnit.SECONDS))
            exitValue()
        } finally {
            if (isAlive) destroyForcibly()
        }
    }

    @Test fun localCollisionDoesNotUnlockAnotherProcess() {
        check(CheckoutBuild.run(root) { _, _ ->
            check(!CheckoutBuild.run(root.resolve(".")) { _, _ -> error("duplicate") })
            check(child("probe") == 20)
        })
        check(child("probe") == 0)
    }

    @Test fun abruptExitLeavesNoReusableReports() {
        check(child("interrupt") == 21)
        check(Files.readString(root.resolve("previous")).isNotEmpty())
        check(CheckoutBuild.run(root) { _, scratch ->
            val previous = Path.of(Files.readString(root.resolve("previous")))
            check(previous != scratch && Files.exists(previous.resolve("TEST-old.xml")))
            Files.list(scratch).use { check(it.findAny().isEmpty) }
        })
    }

    @Test fun exceptionRetiresSelectedInvocationBeforeReopening() {
        lateinit var stale: ProducerSwitch.Invocation
        val failure = IllegalStateException()
        val result = runCatching {
            CheckoutBuild.run(root) { owner, _ ->
                val task = Any()
                stale = owner.open(listOf(ProducerSwitch.Producer(":test", task, listOf("case"))))
                check(stale.beforeRead(task, ":test"))
                check(stale.result(task, ":test", "case", true))
                check(stale.drained(task, ":test", ProducerSwitch.Outcome.FRESH,
                    listOf(ProducerSwitch.Leaf("case", true))))
                throw failure
            }
        }
        check(result.exceptionOrNull() === failure)
        check(CheckoutBuild.run(root) { _, _ ->
            check(!stale.consume({ error("read") }) { error("credit") })
        })
    }
}

internal object CheckoutProbe {
    @JvmStatic fun main(args: Array<String>) {
        val root = Path.of(args[1])
        val entered = CheckoutBuild.run(root) { _, scratch ->
            if (args[0] == "interrupt") {
                Files.writeString(scratch.resolve("TEST-old.xml"), "<testsuite/>")
                Files.writeString(root.resolve("previous"), scratch.toString())
                Runtime.getRuntime().halt(21)
            }
        }
        if (!entered) kotlin.system.exitProcess(20)
    }
}
