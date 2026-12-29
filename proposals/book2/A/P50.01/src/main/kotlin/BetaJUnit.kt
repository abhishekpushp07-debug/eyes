package studio.buildcheck

import java.io.IOException
import java.io.InputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import studio.buildcheck.BetaInventory.Case
import studio.buildcheck.BetaInventory.Result
import studio.buildcheck.BetaInventory.Snapshot
import studio.buildcheck.BetaInventory.Status
import studio.buildcheck.BetaInventory.Suite

private const val maxBytes = 1024 * 1024
private val decimal = Regex("[0-9]+")
private val uncaught = Regex("""(?m)^[ \t]*Exception in thread "[^\r\n]*" \S""")

/** One Gradle JUnit XML file per expected suite. The caller closes the stream. Keep even invalid results. */
internal fun readBetaResult(run: Snapshot, expected: Suite, input: InputStream): Result {
    val invalid = Result(run, expected, 0, 0, 0, 0, false, emptyList(), malformed = true)
    return try {
        val bytes = input.readNBytes(maxBytes + 1)
        if (bytes.size > maxBytes) return invalid
        val parser = DocumentBuilderFactory.newDefaultInstance().apply {
            isNamespaceAware = true
            isXIncludeAware = false
            isExpandEntityReferences = false
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
            setAttribute("jdk.xml.maxElementDepth", "8")
            setAttribute("jdk.xml.elementAttributeLimit", "24")
        }.newDocumentBuilder()
        parser.setErrorHandler(DefaultHandler())
        val suite = parser.parse(bytes.inputStream()).documentElement
        require(suite.tagName == "testsuite" && suite.getAttribute("name") == expected.name)
        suite.result(run, expected)
    } catch (_: IOException) {
        invalid
    } catch (_: SAXException) {
        invalid
    } catch (_: IllegalArgumentException) {
        invalid
    }
}

private fun Element.count(key: String): Int {
    val text = getAttribute(key)
    require(decimal.matches(text))
    return text.toInt()
}

private val suiteFields = setOf("name", "tests", "failures", "errors", "skipped", "time", "timestamp", "hostname")
private val caseFields = setOf("name", "classname", "time")

private fun Element.checkAttributes() {
    for (i in 0 until attributes.length) {
        val field = attributes.item(i)
        require(field.namespaceURI == null)
        if (tagName == "testsuite") require(field.nodeName in suiteFields)
        if (tagName == "testcase") require(field.nodeName in caseFields)
    }
}

private fun Element.result(run: Snapshot, expected: Suite): Result {
    val nodes = ownerDocument.getElementsByTagName("*")
    val cases = mutableListOf<Case>()
    var exception = false
    for (i in 0 until nodes.length) {
        val node = nodes.item(i) as Element
        require(node.namespaceURI == null)
        node.checkAttributes()
        when (node.tagName) {
            "testsuite" -> require(node === this)
            "properties" -> require(node.parentNode === this)
            "property" -> require(node.parentNode.nodeName == "properties")
            "testcase" -> {
                require(node.parentNode === this)
                val status = when {
                    node.getElementsByTagName("error").length > 0 -> Status.ERROR
                    node.getElementsByTagName("failure").length > 0 -> Status.FAILURE
                    node.getElementsByTagName("skipped").length > 0 -> Status.SKIP
                    else -> Status.PASS
                }
                cases.add(Case(node.getAttribute("classname"), node.getAttribute("name"), status))
            }
            "error", "failure", "skipped" -> require(node.parentNode.nodeName == "testcase")
            "system-err", "system-out" -> {
                require(node.parentNode === this || node.parentNode.nodeName == "testcase")
                if (uncaught.containsMatchIn(node.textContent)) exception = true
            }
            else -> throw IllegalArgumentException()
        }
    }
    return Result(run, expected, count("tests"), count("failures"), count("errors"), count("skipped"), exception, cases)
}
