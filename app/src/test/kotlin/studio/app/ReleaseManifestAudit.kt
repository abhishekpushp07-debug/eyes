package studio.app

import org.w3c.dom.Element
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory

internal enum class ManifestIssue { NETWORK, LAUNCHER, EXPORTED, BACKUP, DEBUGGABLE, TEST_ONLY }

internal object ReleaseManifestAudit {
    private const val NONE = 0
    private const val SINGLE = 1
    private const val ANDROID = "http://schemas.android.com/apk/res/android"

    // Use standard JAXP property URIs since Android omits these two XMLConstants fields.
    private const val ACCESS_EXTERNAL_DTD = "http://javax.xml.XMLConstants/property/accessExternalDTD"
    private const val ACCESS_EXTERNAL_SCHEMA = "http://javax.xml.XMLConstants/property/accessExternalSchema"
    private const val MAIN = "android.intent.action.MAIN"
    private const val LAUNCHER = "android.intent.category.LAUNCHER"
    private val network =
        setOf(
            "INTERNET",
            "ACCESS_NETWORK_STATE",
            "CHANGE_NETWORK_STATE",
            "ACCESS_WIFI_STATE",
            "CHANGE_WIFI_STATE",
            "CHANGE_WIFI_MULTICAST_STATE",
        )
    private val components = setOf("activity", "activity-alias", "service", "receiver", "provider")
    private val booleans = setOf("", "false")

    fun inspect(
        input: InputStream,
        backupAttributes: Map<String, String>,
    ): Set<ManifestIssue> {
        val factory =
            DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setAttribute(ACCESS_EXTERNAL_DTD, "")
                setAttribute(ACCESS_EXTERNAL_SCHEMA, "")
            }
        val root = factory.newDocumentBuilder().parse(input).documentElement
        require(root.tagName == "manifest")
        val application = root.children().single { it.tagName == "application" }
        return buildSet {
            if (root.children().any { it.requestsNetwork() }) add(ManifestIssue.NETWORK)
            if (application.android("debuggable") !in booleans) add(ManifestIssue.DEBUGGABLE)
            if (application.android("testOnly") !in booleans) add(ManifestIssue.TEST_ONLY)
            // A save from a newer app, brought back onto an older one, would read there as damaged (ADR-3052).
            if (application.android("restoreAnyVersion") !in booleans) add(ManifestIssue.BACKUP)
            if (application.android("allowBackup") != (backupAttributes["allowBackup"] ?: "false") ||
                backupAttributes.any { (attr, expected) -> application.android(attr) != expected }
            ) {
                add(ManifestIssue.BACKUP)
            }
            addAll(checkExports(application))
        }
    }

    private fun checkExports(application: Element): Set<ManifestIssue> =
        buildSet {
            var launchers = NONE
            for (node in application.children().filter { it.tagName in components }) {
                val filters = node.children().filter { it.tagName == "intent-filter" }.toList()
                val exported = node.android("exported")
                if (exported == "false" || (exported.isEmpty() && filters.isEmpty())) continue
                if (node.tagName == "activity" && exported == "true" && filters.singleOrNull()?.launcher() == true) {
                    launchers++
                } else {
                    add(ManifestIssue.EXPORTED)
                }
            }
            if (launchers != SINGLE) add(ManifestIssue.LAUNCHER)
        }

    private fun Element.launcher(): Boolean {
        val entries = children().map { it.tagName to it.android("name") }.toSet()
        return entries == setOf("action" to MAIN, "category" to LAUNCHER)
    }

    private fun Element.requestsNetwork(): Boolean {
        if (!tagName.startsWith("uses-permission")) return false
        val name = android("name")
        return name.startsWith("android.permission.") && name.substringAfterLast('.') in network
    }

    private fun Element.android(name: String): String = getAttributeNS(ANDROID, name)

    private fun Element.children(): Sequence<Element> =
        sequence {
            val nodes = childNodes
            for (index in NONE until nodes.length) {
                val node = nodes.item(index)
                if (node is Element) yield(node)
            }
        }
}
