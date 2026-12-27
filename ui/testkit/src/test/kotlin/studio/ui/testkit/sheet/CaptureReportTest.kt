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
    private val passed = """<testcase classname="$SUITE" name="episodeOnePicturesAndLabels"/>"""
    private val clean = """<testsuite name="$SUITE" tests="1" failures="0" errors="0">$passed$output</testsuite>"""

    private fun read(
        xml: String,
        revision: String = TEST_CAPTURE_REVISION,
    ): Map<String, String> {
        val directory = Files.createDirectories(root.resolve("app/build/test-results/testDebugUnitTest"))
        Files.writeString(directory.resolve("TEST-$SUITE.xml"), xml)
        return CaptureReport.read(root, names, revision)
    }

    @Test
    fun passingDefaultCaptureSurvivesAnIndependentLargeTextFailure() {
        val sibling = """<testcase classname="$SUITE" name="largeText"><failure/></testcase>"""
        val report = """<testsuite name="$SUITE" tests="2" failures="1" errors="0">$passed$sibling$output</testsuite>"""
        assertEquals(hashes, read(report))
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
        const val SUITE = "studio.app.A11yAuditTest"
        const val ONE = 1
    }
}
