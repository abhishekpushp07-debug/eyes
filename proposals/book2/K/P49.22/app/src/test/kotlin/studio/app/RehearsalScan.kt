package studio.app

import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/** Check merged XML, original class names and DEX markers in the APK and bundle. */
internal object RehearsalScan {
    private val devPackage = Regex("""(^|\.)dev\.""")
    private val rehearsalPackage = Regex("""(^|\.)rehearsal\.""", RegexOption.IGNORE_CASE)
    private val descriptor = Regex("""L([^.;\[\x00\s]+)""")
    // Jump.kt also declares rehearsal-only types outside the dev package.
    val jumpClasses = setOf(
        "studio.script.cli.Jump", "studio.script.cli.JumpSelection", "studio.script.cli.Past",
        "studio.script.cli.Step", "studio.script.cli.LocalSlot", "studio.script.cli.Effect",
    )
    private val jumpDescriptor = Regex(jumpClasses.joinToString("|", "L(?:", ")[;$]") {
        Regex.escape(it.replace('.', '/'))
    })
    private val components = setOf(
        "application", "activity", "activity-alias", "service", "receiver", "provider", "instrumentation",
    )

    private fun checkClass(name: String) {
        check(!devPackage.containsMatchIn(name) && !rehearsalPackage.containsMatchIn(name))
        check(name.substringBefore('$') !in jumpClasses)
    }

    fun inspect(manifest: File, mapping: File?, apk: File) {
        val xml = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder().parse(manifest)
        val nodes = xml.getElementsByTagName("*")
        check(xml.documentElement.tagName == "manifest")
        val pkg = xml.documentElement.getAttribute("package")
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            val attributes = node.attributes
            for (j in 0 until attributes.length) {
                val attribute = attributes.item(j)
                val value = attribute.nodeValue
                check(attribute.localName != "scheme" || !value.equals("studio", ignoreCase = true))
                check(!value.contains("studio://title/", ignoreCase = true))
                val classField = when (attribute.localName) {
                    "name" -> node.localName in components
                    "parentActivityName" -> node.localName == "activity"
                    "targetActivity" -> node.localName == "activity-alias"
                    "appComponentFactory", "backupAgent", "manageSpaceActivity", "zygotePreloadName" ->
                        node.localName == "application"
                    else -> false
                }
                // A class called RehearsalBuild can belong to an unrelated package.
                when {
                    node === xml.documentElement && attribute.nodeName == "package" ->
                        check(!rehearsalPackage.containsMatchIn("$value."))
                    !classField -> check(!value.contains(".rehearsal", ignoreCase = true))
                }
                val name = when {
                    !classField || pkg.isEmpty() -> value
                    value.startsWith('.') -> pkg + value
                    '.' !in value -> "$pkg.$value"
                    else -> value
                }
                checkClass(name)
            }
        }
        mapping?.useLines { lines ->
            var count = 0
            for (line in lines) {
                if (" -> " !in line || line.trimStart().startsWith('#')) continue
                val original = line.substringBefore(" -> ")
                if (line.first().isWhitespace()) {
                    // A moved or inlined member can retain its original owner under a different class.
                    val member = original.substringBefore('(').substringAfterLast(' ')
                    checkClass(member.substringBeforeLast('.', ""))
                } else {
                    checkClass(original)
                    count++
                }
            }
            check(count > 0)
        }
        inspectDex(apk, "classes.dex", "AndroidManifest.xml")
    }

    fun inspectBundle(bundle: File) {
        inspectDex(bundle, "base/dex/classes.dex", "base/manifest/AndroidManifest.xml")
    }

    private fun inspectDex(archive: File, primary: String, manifest: String) {
        ZipFile(archive).use { zip ->
            for (path in listOf(primary, manifest)) {
                check((zip.getEntry(path)?.size ?: 0L) > 0L) { "Missing or empty $path" }
            }
            for (entry in zip.entries()) {
                if (!entry.name.endsWith(".dex")) continue
                val names = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.ISO_8859_1) }
                check("Ldev/" !in names && "/dev/" !in names)
                // Consume each marker once. An L inside a package is part of its name.
                if (names.contains("rehearsal/", ignoreCase = true)) {
                    for (symbol in descriptor.findAll(names)) {
                        check(!rehearsalPackage.containsMatchIn(symbol.groupValues[1].replace('/', '.')))
                    }
                }
                check(!jumpDescriptor.containsMatchIn(names))
                check(!names.contains("studio://title/", ignoreCase = true))
            }
        }
    }
}
