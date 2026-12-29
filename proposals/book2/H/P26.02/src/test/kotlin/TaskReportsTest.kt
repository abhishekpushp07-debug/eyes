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

    private fun consume(run: TaskReports) = run.consume({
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
            for (dir in listOf(first, second)) Files.writeString(dir.resolve("TEST-Suite.xml"), xml)
            check(run.afterTest(b, ":b", "Suite", "case", true))
            check(run.finish(b, ":b", fresh))
            check(!consume(run))
            check(run.afterTest(a, ":a", "Suite", "case", true))
            check(run.finish(a, ":a", fresh))
            check(consume(run) && !consume(run))
        }
    }

    @Test fun previousAndLinkedReportsNeverCount() {
        val stale = Files.writeString(temp.root.toPath().resolve("TEST-old.xml"), xml)
        for (mode in 0..3) listener().use { run ->
            val dir = checkNotNull(run.start(a, ":a"))
            check(run.afterTest(a, ":a", "Suite", "case", true))
            val file = dir.resolve("TEST-Suite.xml")
            when (mode) {
                0 -> Unit
                1 -> Files.createSymbolicLink(file, stale)
                2 -> {
                    Files.move(dir, dir.resolveSibling("old"))
                    Files.createDirectory(dir)
                    Files.writeString(file, xml)
                }
                3 -> {
                    Files.writeString(file, xml)
                    Files.writeString(dir.resolve("other.xml"), xml)
                }
            }
            check(!run.finish(a, ":a", fresh) && !consume(run))
        }
    }

    @Test fun invalidLeafRetiresEvenAfterSuccessfulDrain() {
        listener().use { run ->
            Files.writeString(checkNotNull(run.start(a, ":a")).resolve("TEST-Suite.xml"), xml)
            check(run.afterTest(a, ":a", "Suite", "case", true))
            check(run.finish(a, ":a", fresh))
            check(!run.afterTest(a, ":a", null, "late", true))
            check(!consume(run))
        }
    }

    @Test fun rejectsForeignChildrenAndDisabledSuites() {
        for (bad in listOf(
            xml.replace("/>", """><system-out xmlns="urn:other"/></testcase>"""),
            xml.replace("<testcase", """<properties><property xmlns="urn:other"/></properties><testcase"""),
            xml.replace("tests=", """disabled="1" tests="""),
        )) listener().use { run ->
            Files.writeString(checkNotNull(run.start(a, ":a")).resolve("TEST-Suite.xml"), bad)
            check(run.afterTest(a, ":a", "Suite", "case", true))
            check(!run.finish(a, ":a", fresh) && !consume(run))
        }
    }
}
