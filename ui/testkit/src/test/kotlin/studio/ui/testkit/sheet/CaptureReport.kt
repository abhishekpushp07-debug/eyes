package studio.ui.testkit.sheet

import org.w3c.dom.Element
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import javax.xml.parsers.DocumentBuilderFactory

/** Only the default-size method records pictures. Other scales have independent verdicts. */
internal object CaptureReport {
    // Android omits the two XMLConstants fields for these standard JAXP properties.
    private const val ACCESS_EXTERNAL_DTD = "http://javax.xml.XMLConstants/property/accessExternalDTD"
    private const val ACCESS_EXTERNAL_SCHEMA = "http://javax.xml.XMLConstants/property/accessExternalSchema"
    private const val FIRST_CHILD = 0
    private const val SINGLE_OUTCOME = 1
    private const val SINGLE_STREAM = 1
    private const val SUITE = "studio.app.A11yAuditTest"
    private const val METHOD = "episodeOnePicturesAndLabels"
    private const val REPORT = "app/build/test-results/testDebugUnitTest/TEST-$SUITE.xml"
    private const val PREFIX = "episodePicture="
    private const val REVISION = "episodePictureRevision="
    private val gitId = Regex("[0-9a-f]{40}")
    private val uncaught = Regex("""(?m)^[ \t]*Exception in thread "[^\r\n]*" \S""")
    private val frame = Regex("""[a-z]+-w[1-9]\d{0,3}dp-h[1-9]\d{0,3}dp-(night|notnight)-1\.0\.png""")
    private val receipt = Regex("""episodePicture=(\S+) sha256=([0-9a-f]{64})""")

    fun read(
        root: Path,
        names: List<String>,
        revision: String,
    ): Map<String, String> {
        require(gitId.matches(revision))
        val themes = names.map { requireNotNull(frame.matchEntire(it)).groupValues.last() }
        require(themes.distinct().singleOrNull() != null)
        val suite = load(root.resolve(REPORT))
        require(suite.tagName == "testsuite" && suite.getAttribute("name") == SUITE)
        val case = suite.cases().singleOrNull { it.getAttribute("name") == METHOD }
        require(case != null && case.children().none()) {
            "A passing default-size Episode 1 audit is required"
        }
        val output = suite.captureOutput()
        val stamps = output.filter { REVISION in it }
        require(stamps.singleOrNull() == REVISION + revision) { "Missing or stale capture revision" }
        val lines = output.filter { PREFIX in it }
        require(lines.size == names.size)
        val hashes =
            lines.associate { line ->
                val (name, digest) = requireNotNull(receipt.matchEntire(line)).destructured
                name to digest
            }
        require(hashes.size == names.size && hashes.keys == names.toSet())
        return hashes
    }

    // A sibling may fail independently. Every reported outcome must belong to a direct case.
    private fun Element.cases(): List<Element> {
        val cases = children("testcase").toList()
        require(getElementsByTagName("testcase").length == cases.size)
        require(cases.all { it.getAttribute("classname") == SUITE })
        val names = cases.map { it.getAttribute("name") }
        require(names.distinct().size == names.size && names.all { it in setOf(METHOD, "largeText", "doubleText") })
        checkCount("tests", cases.size)
        val tags = setOf("failure", "error", "skipped")
        val outcomes =
            cases.map { case ->
                case
                    .children()
                    .map { it.tagName }
                    .filter { it in tags }
                    .toList()
            }
        require(outcomes.all { it.distinct().size <= SINGLE_OUTCOME })
        for (tag in tags) {
            // Multiple diagnostics from one case still count as one failed test.
            require(getElementsByTagName(tag).length == outcomes.sumOf { it.count { name -> name == tag } })
            checkCount(if (tag == "skipped") tag else "${tag}s", outcomes.count { tag in it })
        }
        return cases
    }

    private fun Element.checkCount(
        name: String,
        expected: Int,
    ) {
        val value = getAttribute(name)
        require(value.all { it in '0'..'9' } && value.toIntOrNull() == expected)
    }

    // A coroutine failure can appear outside a green testcase in the Gradle report.
    private fun Element.captureOutput(): List<String> {
        val output = requireNotNull(children("system-out").singleOrNull())
        require(getElementsByTagName("system-out").length == SINGLE_STREAM)
        val errors = children("system-err").toList()
        require(errors.size <= SINGLE_STREAM && errors.size == getElementsByTagName("system-err").length)
        for (stream in errors + output) {
            require(stream.children().none() && !uncaught.containsMatchIn(stream.textContent))
        }
        val diagnostics = errors.singleOrNull()?.textContent.orEmpty()
        require(PREFIX !in diagnostics && REVISION !in diagnostics)
        return output.textContent.lines()
    }

    private fun Element.children(tag: String? = null): Sequence<Element> =
        (FIRST_CHILD until childNodes.length)
            .asSequence()
            .mapNotNull { childNodes.item(it) as? Element }
            .filter { tag == null || it.tagName == tag }

    private fun load(path: Path): Element {
        require(Files.isRegularFile(path, NOFOLLOW_LINKS) && path.toRealPath() == path)
        val factory = DocumentBuilderFactory.newDefaultInstance()
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        factory.setAttribute(ACCESS_EXTERNAL_DTD, "")
        factory.setAttribute(ACCESS_EXTERNAL_SCHEMA, "")
        return Files.newInputStream(path, NOFOLLOW_LINKS).use { factory.newDocumentBuilder().parse(it).documentElement }
    }
}
