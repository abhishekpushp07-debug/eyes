package studio.buildcheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.buildcheck.BetaInventory.Case
import studio.buildcheck.BetaInventory.Placeholder
import studio.buildcheck.BetaInventory.Report
import studio.buildcheck.BetaInventory.Result
import studio.buildcheck.BetaInventory.Rule
import studio.buildcheck.BetaInventory.Scan
import studio.buildcheck.BetaInventory.Snapshot
import studio.buildcheck.BetaInventory.Source
import studio.buildcheck.BetaInventory.Status
import studio.buildcheck.BetaInventory.required

class BetaInventoryTest {
    private val run = Snapshot()
    private val sources = required.map { Source(run, it, listOf("a", "b")) }
    private val results = sources.map { source ->
        Result(run, source.suite, 2, 0, 0, 0, false, listOf(
            Case(source.suite.name, "b", Status.PASS), Case(source.suite.name, "a()", Status.PASS)
        ))
    }
    private val first = results.first()
    private val digest = "a".repeat(64)
    private val rules = listOf(Rule(run, "one", digest), Rule(run, "two", null))
    private val scan = Scan(run, listOf(Placeholder("one", digest)))

    private fun check(
        declarations: List<Source> = sources, reports: List<Result> = results,
        policy: List<Rule> = rules, inventory: Scan? = scan
    ) = BetaInventory.check(run, declarations, reports, policy, inventory)

    private fun reject(report: Report, fact: String, cause: String) {
        assertTrue(report.failed)
        val issue = report.facts.single { it.name.endsWith(" $fact") }
        assertTrue("${issue.name} expected $cause, got ${issue.problem}", issue.problem?.contains(cause) == true)
        assertTrue(issue.toString().contains(" not met ("))
    }

    private fun reject(result: Result, cause: String) =
        reject(check(reports = results.drop(1) + result), first.suite.name, cause)

    @Test fun oneLinePerFactInFixedOrder() {
        val report = check(sources.reversed(), results.reversed(), rules.reversed())
        assertEquals(11, required.distinct().size)
        assertFalse(report.failed)
        assertEquals(14, report.facts.size)
        assertEquals(report.facts, check().facts)
        assertTrue(report.facts.all { it.toString() == "${it.name} met" })
    }

    @Test fun removingAnyRequiredClassFailsEvenWithItsOldResult() {
        for (source in sources) {
            reject(check(declarations = sources - source), source.suite.name, "sources=0")
        }
    }

    @Test fun deletingBothCannotShrinkTheRoster() {
        for ((source, result) in sources.zip(results)) {
            val report = check(sources - source, results - result)
            reject(report, source.suite.name, "sources=0")
            assertEquals(1, report.facts.count { it.problem != null })
        }
    }

    @Test fun removingAnyReportFailsEvenWithItsSource() {
        for (result in results) {
            reject(check(reports = results - result), result.suite.name, "reports=0")
        }
    }

    @Test fun duplicateOrMisplacedEvidenceFails() {
        reject(check(sources + sources.first()), first.suite.name, "sources=2")
        reject(check(reports = results + first), first.suite.name, "reports=2")
        reject(first.copy(suite = first.suite.copy(module = ":other")), "reports=0")
        reject(check(reports = results + first.copy(suite = first.suite.copy(module = ":other"))),
            "selection", "unexpected")
    }

    @Test fun evidenceFromAnotherInvocationCannotSubstitute() {
        val other = Snapshot()
        reject(check(sources.drop(1) + sources.first().copy(snapshot = other)), first.suite.name, "snapshot")
        reject(first.copy(snapshot = other), "snapshot")
        reject(check(policy = rules.map { it.copy(snapshot = other) }), "one", "snapshot")
        reject(check(inventory = scan.copy(snapshot = other)), "inventory", "snapshot")
    }

    @Test fun countsAndUncaughtExceptionsAreCheckedEvenWithPassingCases() {
        reject(first.copy(tests = 1), "tests=1")
        reject(first.copy(failures = 1), "failures=1")
        reject(first.copy(errors = -1), "errors=-1")
        reject(first.copy(skipped = 1), "skipped=1")
        reject(first.copy(uncaught = true), "uncaught")
    }

    @Test fun failuresCannotHideBehindPassingCounts() {
        for (status in listOf(Status.FAILURE, Status.SKIP, Status.ERROR)) {
            reject(first.copy(cases = first.cases.map { it.copy(status = status) }), "nonpassing cases=2")
        }
        reject(first.copy(cases = first.cases.map { it.copy(className = "foreign.Test") }), "foreign")
    }

    @Test fun duplicateRenamedAndMissingMethodsFailAfterRunnerNormalization() {
        val a = first.cases.last()
        reject(first.copy(cases = listOf(a, a.copy(method = "a"))), "case mismatch")
        reject(first.copy(cases = listOf(a, a.copy(method = "other"))), "case mismatch")
        reject(first.copy(tests = 1, cases = listOf(a)), "expected=2 observed=1")
    }

    @Test fun discoveryMustFindDistinctNonemptyMethods() {
        for (methods in listOf(emptyList(), listOf(""), listOf("a", "a"), listOf("a()"))) {
            val source = sources.first().copy(methods = methods)
            reject(check(sources.drop(1) + source), first.suite.name, "invalid source")
        }
    }

    @Test fun noScanCannotProveAbsence() {
        reject(check(inventory = null), "inventory", "missing scan")
        reject(check(inventory = null), "two", "missing scan")
        assertFalse(check(inventory = Scan(run, emptyList())).failed)
        assertFalse(check(policy = emptyList(), inventory = Scan(run, emptyList())).failed)
    }

    @Test fun approvalAppliesOnlyToOneIdAndVersion() {
        reject(check(inventory = Scan(run, listOf(Placeholder("two", digest)))), "two", "unapproved")
        reject(check(inventory = Scan(run, listOf(Placeholder("one", "b".repeat(64))))), "one", "version")
        reject(check(policy = listOf(Rule(run, "one", "bad"))), "one", "invalid approval")
        reject(check(inventory = Scan(run, listOf(Placeholder("new", digest)))), "new", "rules=0")
    }

    @Test fun duplicatesCannotMaskConflicts() {
        reject(check(policy = rules + Rule(run, "one", null)), "one", "rules=2")
        reject(check(inventory = Scan(run, scan.placeholders + scan.placeholders)), "one", "observed=2")
    }

    @Test fun malformedIdCannotInjectReportLines() {
        val report = check(inventory = Scan(run, listOf(Placeholder("id\nextra", digest))))
        assertTrue(report.failed)
        assertTrue(report.facts.all { '\n' !in it.toString() })
        assertTrue(report.facts.any { it.problem == "invalid id" })
    }

    private val name = first.suite.name
    private val xml = """
        <testsuite name="$name" tests="2" failures="0" skipped="0" errors="0" time="0.5">
          <properties/>
          <testcase classname="$name" name="b" time="0.4"/>
          <testcase classname="$name" name="a()"><system-out>sample</system-out></testcase>
          <system-err><![CDATA[synthetic]]></system-err>
        </testsuite>
    """.trimIndent()

    private fun read(text: String) = readBetaResult(run, first.suite, text.byteInputStream())

    @Test fun gradleXmlUsesSuiteAndCaseIdentity() {
        assertEquals(first, read(xml))
        reject(read(xml.replaceFirst(name, "other")), "invalid report")
        reject(read(xml.replace("classname=\"$name\"", "classname=\"other\"")), "foreign")
        reject(read(xml.replace("name=\"b\"", "name=\"a\"")), "case mismatch")
    }

    @Test fun skippedFailedOrMissingXmlCasesCannotPass() {
        for (tag in listOf("skipped", "failure", "error")) {
            reject(read(xml.replace("<system-out>", "<$tag/> <system-out>")), "nonpassing cases=1")
        }
        reject(read(xml.replace("<testcase classname=\"$name\" name=\"b\" time=\"0.4\"/>", "")), "cases=1")
        reject(read(xml.replace("errors=\"0\"", "errors=\"1\"")), "errors=1")
    }

    @Test fun malformedAndUnsupportedReportsLeaveAFailingRecord() {
        val invalid = listOf(
            "", "<testsuite>", "<!DOCTYPE testsuite>$xml", xml + " ".repeat(1024 * 1024),
            xml.replace("skipped=\"0\"", ""), xml.replace("tests=\"2\"", "tests=\"999999999999999\""),
            xml.replace("<properties/>", "<properties><testcase/></properties>"),
            xml.replace("sample", "<x:failure xmlns:x=\"urn:example\"/>")
        )
        for (text in invalid) reject(read(text), "invalid report")
        reject(check(reports = results + read("")), name, "reports=2")
    }

    @Test fun unsupportedCaseAndSuiteStatusCannotPass() {
        for (attr in listOf("disabled='true'", "status='skipped'", "xmlns:x='urn:example' x:status='skipped'")) {
            reject(read(xml.replaceFirst("<testcase ", "<testcase $attr ")), "invalid report")
            reject(read(xml.replaceFirst("<testsuite ", "<testsuite $attr ")), "invalid report")
        }
    }

    @Test fun capturedOutputIsCheckedWithoutEchoingIt() {
        val result = read(xml.replace("synthetic", "Exception in thread \"worker\" sentinel"))
        val report = check(reports = results.drop(1) + result)
        reject(report, name, "uncaught")
        assertFalse(report.facts.joinToString().contains("sentinel"))
    }
}
