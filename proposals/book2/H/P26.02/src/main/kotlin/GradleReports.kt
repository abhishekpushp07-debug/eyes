import java.nio.file.Files
import java.nio.file.Path
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.helpers.DefaultHandler

/** Keep class and parameterized name distinct even if either contains punctuation. */
internal fun reportId(className: String, name: String): String {
    require(className.isNotBlank() && name.isNotBlank())
    return "${className.length}:$className$name"
}

private fun Element.children(): Sequence<Element> = sequence {
    var child = firstChild
    while (child != null) {
        when (child.nodeType) {
            Node.ELEMENT_NODE -> {
                require(child.namespaceURI == null)
                yield(child as Element)
            }
            Node.COMMENT_NODE -> Unit
            else -> require(child.nodeType == Node.TEXT_NODE && child.nodeValue.isBlank())
        }
        child = child.nextSibling
    }
}

private val suiteAttributes = setOf(
    "name", "tests", "skipped", "failures", "errors", "disabled", "timestamp", "hostname", "time",
)
private val caseAttributes = setOf("name", "classname", "time")

private fun Element.checkAttributes(allowed: Set<String>) {
    for (i in 0 until attributes.length) require(attributes.item(i).nodeName in allowed)
}

// One standard Gradle XML file per suite. Never turn a retry or unknown verdict into a pass.
private fun readLeaves(files: Iterable<Path>): List<ProducerSwitch.Leaf> {
    val parser = DocumentBuilderFactory.newDefaultInstance().apply {
        setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
        setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        isNamespaceAware = true
    }.newDocumentBuilder().apply { setErrorHandler(DefaultHandler()) }
    val leaves = mutableListOf<ProducerSwitch.Leaf>()
    for (file in files) {
        val suite = Files.newInputStream(file).use { parser.parse(it).documentElement }
        require(suite.namespaceURI == null && suite.tagName == "testsuite")
        suite.checkAttributes(suiteAttributes)
        require(!suite.hasAttribute("disabled") || suite.getAttribute("disabled") == "0")
        for (count in listOf("skipped", "failures", "errors")) require(suite.getAttribute(count) == "0")
        val start = leaves.size
        for (item in suite.children()) {
            when (item.tagName) {
                "properties" -> require(item.children().all { it.tagName == "property" && it.children().none() })
                "system-out", "system-err" -> require(item.getElementsByTagName("*").length == 0)
                "testcase" -> {
                    item.checkAttributes(caseAttributes)
                    require(item.children().all {
                        it.tagName in setOf("system-out", "system-err") && it.getElementsByTagName("*").length == 0
                    })
                    val id = reportId(item.getAttribute("classname"), item.getAttribute("name"))
                    leaves.add(ProducerSwitch.Leaf(id, true))
                }
                else -> error("Unexpected suite element")
            }
        }
        require(leaves.size > start && suite.getAttribute("tests").toInt() == leaves.size - start)
    }
    return leaves
}

internal fun ProducerSwitch.Invocation.drainXml(
    task: Any,
    path: String,
    outcome: ProducerSwitch.Outcome,
    files: Iterable<Path>,
): Boolean {
    val leaves = try {
        if (outcome == ProducerSwitch.Outcome.FRESH) readLeaves(files) else emptyList()
    } catch (_: Exception) {
        cancel()
        return false
    }
    return drained(task, path, outcome, leaves)
}
