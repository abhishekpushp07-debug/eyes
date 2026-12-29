package studio.app

import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/** Check merged XML, original class names before obfuscation and every DEX in the APK. */
internal object RehearsalScan {
    private val devPackage = Regex("""(^|\.)dev\.""")

    fun inspect(manifest: File, mapping: File?, apk: File) {
        val xml = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder().parse(manifest)
        val nodes = xml.getElementsByTagName("*")
        check(xml.documentElement.tagName == "manifest")
        for (i in 0 until nodes.length) {
            val attributes = nodes.item(i).attributes
            for (j in 0 until attributes.length) {
                val attribute = attributes.item(j)
                val value = attribute.nodeValue
                check(attribute.localName != "scheme" || !value.equals("studio", ignoreCase = true))
                check(!value.contains("studio://title/", ignoreCase = true))
                check(!devPackage.containsMatchIn(value) && !value.contains(".rehearsal", ignoreCase = true))
            }
        }
        mapping?.useLines { lines ->
            var count = 0
            for (line in lines) {
                if (line.startsWith('#') || line.firstOrNull()?.isWhitespace() != false || " -> " !in line) continue
                check(!devPackage.containsMatchIn(line.substringBefore(" -> ")))
                count++
            }
            check(count > 0)
        }
        ZipFile(apk).use { zip ->
            check(zip.getEntry("classes.dex") != null && zip.getEntry("AndroidManifest.xml") != null)
            for (entry in zip.entries()) {
                if (!entry.name.endsWith(".dex")) continue
                val names = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.ISO_8859_1) }
                check("Ldev/" !in names && "/dev/" !in names)
                check(!names.contains("studio://title/", ignoreCase = true))
            }
        }
    }
}
