import java.io.File
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

private const val ANDROID = "http://schemas.android.com/apk/res/android"

// P39 has an exact set. A matching extra row can never authorize another permission.
private val allowed = mapOf(
    "android.permission.POST_NOTIFICATIONS" to "Yes",
    "android.permission.RECEIVE_BOOT_COMPLETED" to "No",
)

private fun requests(merged: File): Set<String> {
    val factory = DocumentBuilderFactory.newDefaultNSInstance().apply {
        setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
        setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
    }
    val root = factory.newDocumentBuilder().parse(merged).documentElement
    require(root.tagName == "manifest" && root.namespaceURI == null) { "Expected a merged manifest" }
    val elements = root.getElementsByTagName("*")
    val requested = mutableSetOf<String>()
    for (index in 0 until elements.length) {
        val element = elements.item(index) as Element
        val tag = element.localName
        if (tag == "service" && element.hasAttributeNS(ANDROID, "foregroundServiceType")) {
            error("Unexpected foregroundServiceType ${element.getAttributeNS(ANDROID, "foregroundServiceType")}")
        }
        if (!tag.startsWith("uses-permission")) continue
        val name = element.getAttributeNS(ANDROID, "name")
        require(element.parentNode == root && element.namespaceURI == null &&
            tag in setOf("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m")) {
            "Unsupported request <$tag> $name"
        }
        require(name.isNotBlank()) { "Missing android:name on <$tag>" }
        require(name in allowed) { "Permission forbidden in phase 39: $name" }
        require(requested.add(name)) { "Duplicate request for $name" }
    }
    return requested
}

private fun rows(ledger: File): Set<String> {
    val lines = ledger.readLines()
    require(lines.take(2) == listOf(
        "| Permission | Phase | Player reason | Asked at runtime? |",
        "| --- | --- | --- | --- |",
    )) { "Expected the four permission columns" }
    val documented = mutableSetOf<String>()
    for (row in lines.drop(2)) {
        val cells = row.split('|').map { it.trim() }
        require(cells.size == 6 && cells.first().isEmpty() && cells.last().isEmpty()) { "Malformed row $row" }
        val name = cells[1]
        require(name in allowed) { "Unexpected permission row $name" }
        require(documented.add(name)) { "Duplicate permission row $name" }
        require(cells[2] == "39" && cells[3].any { it.isLetter() } && cells[4] == allowed[name]) {
            "Check phase, player reason and runtime answer for $name"
        }
    }
    return documented
}

/** Compare the supplied merged artifact with the player ledger. Wiring to the release variant is separate. */
internal fun checkPermissions(merged: File, ledger: File) {
    val manifest = requests(merged)
    val documented = rows(ledger)
    require(manifest == documented) {
        "Undocumented requests ${manifest - documented}, unused rows ${documented - manifest}"
    }
    require(manifest == allowed.keys) { "Missing phase 39 permissions ${allowed.keys - manifest}" }
}
