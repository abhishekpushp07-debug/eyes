import java.nio.file.Files
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TaskReportsTest {
    @get:Rule val temp = TemporaryFolder()
    private val owner = ProducerSwitch()
    private val a = Any()
    private val b = Any()
    private val fresh = ProducerSwitch.Outcome.FRESH
    private val xml = """<testsuite tests="1" skipped="0" failures="0" errors="0">
        <testcase classname="Suite" name="case"/></testsuite>"""
    private val cases = listOf(reportId("Suite", "case"))
    private fun listener(both: Boolean = false) = TaskReports(owner, buildList {
        add(ProducerSwitch.Producer(":a", a, cases))
        if (both) add(ProducerSwitch.Producer(":b", b, cases))
    }, temp.root.toPath())

    private fun consume(run: TaskReports) = run.complete(true, {
        ProducerSwitch.Inputs(
            listOf(listOf(LedgerEligibility.Definition("item", setOf("JVM")))),
            listOf(LedgerEligibility.Row("item", "done")),
        )
    }) { check(it.single().id == "item") }

    @Test fun parallelTasksMayHaveTheSameSuiteAndFileName() {
        listener(true).use { run ->
            val first = checkNotNull(run.start(a, ":a"))
            val second = checkNotNull(run.start(b, ":b"))
            check(first != second)
            run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
            run.writeReport(b, ":b") { it.write(xml.toByteArray()) }
            check(run.beforeTest(b, ":b", b, "Suite", "case"))
            check(run.afterTest(b, ":b", b, true))
            check(run.finish(b, ":b", fresh))
            check(run.beforeTest(a, ":a", a, "Suite", "case"))
            check(run.afterTest(a, ":a", a, true))
            check(run.finish(a, ":a", fresh))
            check(consume(run) && !consume(run))
        }
    }

    @Test fun copiedReportWithMatchingCallbacksHasNoWriter() {
        listener(true).use { run ->
            val first = checkNotNull(run.start(a, ":a")).resolve("TEST-0.xml")
            val second = checkNotNull(run.start(b, ":b")).resolve("TEST-0.xml")
            for ((task, path) in listOf(a to ":a", b to ":b")) {
                check(run.beforeTest(task, path, task, "Suite", "case"))
                check(run.afterTest(task, path, task, true))
            }
            run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
            check(run.finish(a, ":a", fresh))
            Files.copy(first, second)
            check(!Files.isSameFile(first, second))
            check(!run.finish(b, ":b", fresh))
            check(!run.complete(true, { error("read") }) { error("credit") })
        }
    }

    @Test fun oneXmlFileCannotProveTwoProducers() {
        listener(true).use { run ->
            val first = checkNotNull(run.start(a, ":a")).resolve("TEST-0.xml")
            val second = checkNotNull(run.start(b, ":b")).resolve("TEST-0.xml")
            run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
            Files.createLink(second, first)
            for ((task, path) in listOf(a to ":a", b to ":b")) {
                check(run.beforeTest(task, path, task, "Suite", "case"))
                check(run.afterTest(task, path, task, true))
            }
            check(run.finish(a, ":a", fresh))
            check(!run.finish(b, ":b", fresh))
            check(!consume(run))
        }
    }

    @Test fun previousAndLinkedReportsNeverCount() {
        val stale = Files.writeString(temp.root.toPath().resolve("TEST-old.xml"), xml)
        for (mode in 0..3) listener().use { run ->
            val dir = checkNotNull(run.start(a, ":a"))
            check(run.beforeTest(a, ":a", a, "Suite", "case"))
            check(run.afterTest(a, ":a", a, true))
            val file = dir.resolve("TEST-0.xml")
            when (mode) {
                0 -> Unit
                1 -> Files.createSymbolicLink(file, stale)
                2 -> {
                    Files.move(dir, dir.resolveSibling("old"))
                    Files.createDirectory(dir)
                    Files.writeString(file, xml)
                }
                3 -> {
                    run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
                    Files.writeString(dir.resolve("other.xml"), xml)
                }
            }
            check(!run.finish(a, ":a", fresh) && !consume(run))
        }
    }

    @Test fun invalidLeafRetiresEvenAfterSuccessfulDrain() {
        listener().use { run ->
            checkNotNull(run.start(a, ":a"))
            run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
            check(run.beforeTest(a, ":a", a, "Suite", "case"))
            check(run.afterTest(a, ":a", a, true))
            check(run.finish(a, ":a", fresh))
            check(!run.afterTest(a, ":a", Any(), true))
            check(!consume(run))
        }
    }

    @Test fun rejectsForeignChildrenAndDisabledSuites() {
        for (bad in listOf(
            xml.replace("/>", """><system-out xmlns="urn:other"/></testcase>"""),
            xml.replace("<testcase", """<properties><property xmlns="urn:other"/></properties><testcase"""),
            xml.replace("tests=", """disabled="1" tests="""),
        )) listener().use { run ->
            checkNotNull(run.start(a, ":a"))
            run.writeReport(a, ":a") { it.write(bad.toByteArray()) }
            check(run.beforeTest(a, ":a", a, "Suite", "case"))
            check(run.afterTest(a, ":a", a, true))
            check(!run.finish(a, ":a", fresh) && !consume(run))
        }
    }

    @Test fun equalDescriptorsCannotExchangeResultsAcrossTasks() {
        data class Leaf(val id: Int)
        for (mode in 0..3) listener(true).use { run ->
            val x = Leaf(1)
            val y = Leaf(1)
            checkNotNull(run.start(a, ":a"))
            checkNotNull(run.start(b, ":b"))
            check(run.beforeTest(a, ":a", x, "Suite", "case"))
            check(!when (mode) {
                0 -> run.afterTest(a, ":a", y, true)
                1 -> run.afterTest(b, ":b", x, true)
                2 -> run.beforeTest(b, ":b", x, "Suite", "case")
                else -> run.afterTest(a, ":b", x, true)
            })
            check(!consume(run))
        }
    }

    @Test fun admitOnlyOneLiveStartPerEnrolledLeaf() {
        for (mode in 0..4) listener().use { run ->
            checkNotNull(run.start(a, ":a"))
            run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
            when (mode) {
                0 -> owner.edit {}
                1 -> check(run.beforeTest(a, ":a", a, "Suite", "case"))
                2 -> {
                    check(run.beforeTest(a, ":a", a, "Suite", "case"))
                    check(run.afterTest(a, ":a", a, true))
                }
                3 -> check(!run.afterTest(a, ":a", Any(), true))
            }
            val name = if (mode == 4) "extra" else "case"
            check(!run.beforeTest(a, ":a", b, "Suite", name))
            check(!run.finish(a, ":a", fresh) && !consume(run))
        }
    }

    @Test fun unfinishedEnrolledLeafBlocksMatchingXml() {
        listener().use { run ->
            checkNotNull(run.start(a, ":a"))
            run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
            check(run.beforeTest(a, ":a", a, "Suite", "case"))
            check(!run.finish(a, ":a", fresh) && !consume(run))
        }
    }

    @Test fun failedOrPrematureCompletionIsTerminal() {
        for (early in listOf(false, true)) listener().use { run ->
            checkNotNull(run.start(a, ":a"))
            run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
            check(run.beforeTest(a, ":a", a, "Suite", "case"))
            check(run.afterTest(a, ":a", a, true))
            if (!early) check(run.finish(a, ":a", fresh))
            check(!run.complete(early, { error("read") }) { error("credit") })
            if (early) check(!run.finish(a, ":a", fresh))
            check(!consume(run))
        }
    }

    @Test fun completedDescriptorCannotStartAnotherLeaf() {
        listener(true).use { run ->
            checkNotNull(run.start(a, ":a"))
            checkNotNull(run.start(b, ":b"))
            check(run.beforeTest(a, ":a", a, "Suite", "case"))
            check(run.afterTest(a, ":a", a, true))
            check(!run.beforeTest(b, ":b", a, "Suite", "case"))
            check(!consume(run))
        }
    }

    @Test fun finishedReportsMustSurviveUntilLedgerRead() {
        for (mode in 0..4) listener(true).use { run ->
            fun pass(task: Any, path: String): java.nio.file.Path {
                val file = checkNotNull(run.start(task, path)).resolve("TEST-0.xml")
                run.writeReport(task, path) { it.write(xml.toByteArray()) }
                check(run.beforeTest(task, path, task, "Suite", "case"))
                check(run.afterTest(task, path, task, true))
                check(run.finish(task, path, fresh))
                return file
            }
            val first = pass(a, ":a")
            val second = pass(b, ":b")
            when (mode) {
                0 -> Files.writeString(first, xml.replace("Suite", "Stale"))
                1 -> Files.delete(first)
                2 -> Files.copy(first, first.resolveSibling("TEST-extra.xml"))
                3 -> {
                    val saved = Files.move(first, first.resolveSibling("saved"))
                    Files.move(second, first)
                    Files.move(saved, second)
                }
                4 -> Files.writeString(second, xml.replace("failures", "unknown"))
            }
            check(!run.complete(true, { error("read after report change $mode") }) { error("credit") })
            check(!consume(run))
        }
    }

    @Test fun lateCopyDuringReadCannotReachEffect() {
        listener().use { run ->
            val file = checkNotNull(run.start(a, ":a")).resolve("TEST-0.xml")
            run.writeReport(a, ":a") { it.write(xml.toByteArray()) }
            check(run.beforeTest(a, ":a", a, "Suite", "case"))
            check(run.afterTest(a, ":a", a, true))
            check(run.finish(a, ":a", fresh))
            var credited = false
            val result = runCatching {
                run.complete(true, {
                    Files.writeString(file, xml.replace("Suite", "Stale"))
                    ProducerSwitch.Inputs(
                        listOf(listOf(LedgerEligibility.Definition("item", setOf("JVM")))),
                        listOf(LedgerEligibility.Row("item", "done")),
                    )
                }) { credited = true }
            }
            check(result.exceptionOrNull() is IllegalStateException && !credited && !consume(run))
        }
    }
}
