import java.nio.file.Files
import org.junit.Test

class GradleReportsTest {
    private val owner = ProducerSwitch()
    private val task = Any()
    private val id = reportId("a.B", "c[0] & d")
    private val head = """<testsuite tests="1" errors="0" skipped="0" failures="0">"""
    private val case = """<testcase classname="a.B" name="c[0] &amp; d">"""
    private val valid = "$head<properties/>$case</testcase><system-out><![CDATA[ok]]></system-out></testsuite>"

    private fun verify(vararg reports: String, ids: List<String> = listOf(id)): Boolean {
        val run = owner.open(listOf(ProducerSwitch.Producer(":test", task, ids)))
        check(run.beforeRead(task, ":test"))
        ids.forEach { check(run.result(task, ":test", it, true)) }
        val files = reports.map { Files.createTempFile("suite", ".xml") }
        try {
            files.forEachIndexed { i, file -> Files.writeString(file, reports[i]) }
            val ok = run.drainXml(task, ":test", ProducerSwitch.Outcome.FRESH, files)
            if (ok) run.cancel() else check(!run.drained(task, ":test", ProducerSwitch.Outcome.FRESH,
                ids.map { ProducerSwitch.Leaf(it, true) }))
            return ok
        } finally {
            files.forEach { Files.deleteIfExists(it) }
        }
    }

    @Test fun combinesSuitesWithIndependentClassAndParameterNames() {
        val second = valid.replace("a.B", "a.").replace("c[0]", "Bc[0]")
        check(verify(second, valid, ids = listOf(id, reportId("a.", "Bc[0] & d"))))
        check(!verify(second))
        check(!verify(valid, valid))
        check(!verify())
    }

    @Test fun neverCreditsContradictoryVerdicts() {
        for (tag in listOf("failure", "error", "skipped", "flakyFailure", "rerunFailure")) {
            check(!verify(valid.replace(case, "$case<$tag/>")))
        }
        for (count in listOf("errors", "skipped", "failures")) check(!verify(valid.replace("$count=\"0", "$count=\"1")))
        check(!verify(valid.replace("tests=\"1", "tests=\"2")))
        check(!verify(valid.replace("classname", "status")))
    }

    @Test fun refusesUnknownVerdictAttributes() {
        for (attribute in listOf("status", "result", "disabled", "skipped", "failed")) {
            check(!verify(valid.replace("<testcase ", "<testcase $attribute='true' ")))
            check(!verify(valid.replace("<testsuite ", "<testsuite $attribute='true' ")))
        }
        check(verify(valid.replace("<testcase ", "<testcase time='0.3' ")))
    }

    @Test fun malformedOrMissingIdentityRetiresTheInvocation() {
        check(!verify(valid.dropLast(1)))
        check(!verify("<!DOCTYPE testsuite>$valid"))
        check(!verify(valid.replace("a.B", " ")))
        check(!verify(valid.replace("testcase", "unknown")))
    }
}
