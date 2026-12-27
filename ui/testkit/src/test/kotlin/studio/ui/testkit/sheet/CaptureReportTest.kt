package studio.ui.testkit.sheet

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal const val TEST_CAPTURE_REVISION = "0123456789abcdef0123456789abcdef01234567"

internal class CaptureReportTest {
    @get:Rule val folder = TemporaryFolder()
    private val root by lazy { folder.newFolder("checkout").toPath().toRealPath() }
    private val names =
        listOf("lock", "conversation", "proof", "tool", "day", "ending").map { "$it-w1dp-h1dp-night-1.0.png" }
    private val hashes =
        names.associateWith { MessageDigest.getInstance("SHA-256").digest(it.encodeToByteArray()).toHexString() }
    private val receipts = hashes.map { (name, digest) -> "episodePicture=$name sha256=$digest" }.joinToString("\n")
    private val marker = "episodePictureRevision=$TEST_CAPTURE_REVISION"
    private val other = TEST_CAPTURE_REVISION.dropLast(ONE) + "8"
    private val output = "<system-out><![CDATA[$receipts\n$marker]]></system-out>"
    private val clean = defaultReport(output)

    private fun read(
        xml: String,
        revision: String = TEST_CAPTURE_REVISION,
    ): Map<String, String> {
        val directory = Files.createDirectories(root.resolve("app/build/test-results/testDebugUnitTest"))
        Files.writeString(directory.resolve("TEST-$SUITE.xml"), xml)
        return CaptureReport.read(root, names, revision)
    }

    @Test
    fun aHiddenSecondDefaultVerdictCannotCertifyThePictures() {
        val failed = PASSED.replace("/>", "><failure/></testcase>")
        for (extra in listOf(failed, PASSED)) {
            assertFailsWith<IllegalArgumentException> {
                read(clean.replace(PASSED, "$PASSED<details>$extra</details>"))
            }
        }
    }

    @Test
    fun suiteTotalsCannotContradictTheDefaultOrItsSiblings() {
        val skipped = """<testcase classname="$SUITE" name="doubleText"><skipped/></testcase>"""
        val both =
            clean
                .replace("tests=\"1\"", "tests=\"2\"")
                .replace("skipped=\"0\"", "skipped=\"1\"")
                .replace(PASSED, skipped + PASSED)
        assertEquals(hashes, read(both))
        val contradictions =
            listOf(
                clean.replace("tests=\"1\"", "tests=\"0\""),
                clean.replace("errors=\"0\"", "errors=\"1\""),
                clean.replace("failures=\"0\"", "failures=\"1\""),
                both.replace("skipped=\"1\"", "skipped=\"0\""),
            )
        for (invalid in contradictions) {
            assertFailsWith<IllegalArgumentException> { read(invalid) }
        }
    }

    @Test
    fun anOrphanFailureCannotBeAttributedToAnotherTextScale() {
        assertFailsWith<IllegalArgumentException> { read(clean.replace(PASSED, PASSED + "<failure/>")) }
    }

    @Test
    fun passingDefaultCaptureSurvivesAnIndependentLargeTextFailure() {
        val report = withLargeFailure(clean)
        assertEquals(hashes, read(report))
        assertEquals(hashes, read(report.replace("<failure/>", "<failure/><failure/>")))
    }

    @Test
    fun aSiblingCannotBeBothSkippedAndFailed() {
        val conflict =
            withLargeFailure(clean)
                .replace("skipped=\"0\"", "skipped=\"1\"")
                .replace("<failure/>", "<failure/><skipped/>")
        assertFailsWith<IllegalArgumentException> { read(conflict) }
    }

    @Test
    fun eachScaleHasOneRecognisedMethod() {
        val report = withLargeFailure(clean)
        assertFailsWith<IllegalArgumentException> { read(report.replace("largeText", "unknown")) }
        val duplicate =
            report
                .replace("tests=\"2\"", "tests=\"3\"")
                .replace(PASSED, """$PASSED<testcase classname="$SUITE" name="largeText"/>""")
        assertFailsWith<IllegalArgumentException> { read(duplicate) }
    }

    @Test
    fun absentOrSignedCountersCannotCertifyThePictures() {
        assertFailsWith<IllegalArgumentException> { read(clean.replace("skipped=\"0\"", "")) }
        assertFailsWith<IllegalArgumentException> { read(clean.replace("tests=\"1\"", "tests=\"+1\"")) }
    }

    @Test
    fun aDifferentValidRevisionCannotReuseTheSameSixReceipts() {
        assertEquals(hashes, read(clean))
        assertFailsWith<IllegalArgumentException> { read(clean, other) }
    }

    @Test
    fun revisionMustAppearOnceOnItsOwnOutputLine() {
        for (line in listOf("", "$marker\n$marker", "$marker\nepisodePictureRevision=$other", "prefix $marker")) {
            assertFailsWith<IllegalArgumentException> { read(clean.replace(marker, line)) }
        }
    }

    @Test
    fun prefixedConflictsCannotAccompanyValidReceipts() {
        val extras = listOf("episodePictureRevision=$other", receipts.substringBefore('\n'))
        for (extra in extras) {
            assertFailsWith<IllegalArgumentException> { read(clean.replace(marker, "$marker\nprefix $extra")) }
        }
    }

    @Test
    fun evenMatchingRevisionsRequireFortyLowercaseHexDigits() {
        val revision = TEST_CAPTURE_REVISION
        val malformed = listOf(revision.dropLast(ONE), revision + "0", revision.uppercase(), revision.replace('a', 'g'))
        for (invalid in malformed) {
            assertFailsWith<IllegalArgumentException> { read(clean.replace(revision, invalid), invalid) }
        }
    }

    @Test
    fun nestedOutputCannotSupplySuiteReceipts() {
        val nested = "<details>$output</details>"
        val wrapped = "<system-out><details><![CDATA[$receipts\n$marker]]></details></system-out>"
        for (invalid in listOf(nested, wrapped)) {
            assertFailsWith<IllegalArgumentException> { read(clean.replace(output, invalid)) }
        }
    }

    @Test
    fun uncaughtWorkerExceptionInvalidatesAnOtherwisePassingReport() {
        val crash = """Exception in thread "worker" java.lang.IllegalStateException: synthetic"""
        assertFailsWith<IllegalArgumentException> { read(withErrorStream(crash)) }
    }

    @Test
    fun errorStreamCannotAddAConflictingRevisionOrDuplicateReceipt() {
        assertFailsWith<IllegalArgumentException> { read(withErrorStream("episodePictureRevision=$other")) }
        assertFailsWith<IllegalArgumentException> { read(withErrorStream(receipts.substringBefore('\n'))) }
    }

    private fun withErrorStream(line: String) =
        clean.replace(output, "$output<system-err><![CDATA[$line]]></system-err>")

    private companion object {
        const val ONE = 1
    }
}

internal const val SUITE = "studio.app.A11yAuditTest"
internal const val PASSED = """<testcase classname="$SUITE" name="episodeOnePicturesAndLabels"/>"""

internal fun defaultReport(output: String): String =
    """<testsuite name="$SUITE" tests="1" failures="0" errors="0" skipped="0">$PASSED$output</testsuite>"""

internal fun withLargeFailure(xml: String): String {
    val sibling = """<testcase classname="$SUITE" name="largeText"><failure/></testcase>"""
    return xml
        .replace("tests=\"1\"", "tests=\"2\"")
        .replace("failures=\"0\"", "failures=\"1\"")
        .replace(PASSED, PASSED + sibling)
}
