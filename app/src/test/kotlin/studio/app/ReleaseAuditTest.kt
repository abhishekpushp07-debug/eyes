package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Only the dedicated releaseAudit task can publish facts about release inputs. */
internal class ReleaseAuditTest {
    @get:Rule
    val directory = TemporaryFolder()

    @Test
    fun bothReleaseHostsAndSecondaryDexAreChecked() {
        val hosts = listOf("main/hub", "solo")
        for (host in hosts + listOf("debug", "hubTest")) {
            val source = directory.root.resolve("app/src/$host/kotlin/Probe.kt")
            requireNotNull(source.parentFile).mkdirs()
            source.writeText("android.util.Log.w(tag, privateMessage)")
        }
        assertEquals(hosts.size, unsafeLogs(directory.root))
        val apk = directory.newFile("delivery.apk")
        ZipOutputStream(apk.outputStream()).use { zip ->
            for (name in listOf(
                "AndroidManifest.xml",
                "classes.dex",
                "assets/titles/public/title.pack",
                "classes2.dex",
            )) {
                zip.putNextEntry(ZipEntry(name))
                if (name == "classes2.dex") zip.write("studio.debug.menu".encodeToByteArray())
                zip.closeEntry()
            }
        }
        assertEquals(ONE, packaged(apk))
    }

    @Test
    fun onlyMeasuredLibrariesAndPacksReachTheApk() {
        val paths = listOf("lib/arm64-v8a/a.so", "lib/armeabi-v7a/a.so", "assets/titles/sample/title.pack")
        val apk = directory.newFile("sample.apk")
        val bundle = directory.newFile("sample.aab")

        fun write(
            file: File,
            entries: List<String>,
            changed: String? = null,
        ) {
            ZipOutputStream(file.outputStream()).use { zip ->
                for (path in entries) {
                    zip.putNextEntry(ZipEntry(if (file == bundle) "base/$path" else path))
                    zip.write(if (path == changed) ONE else NONE)
                    zip.closeEntry()
                }
            }
        }

        write(bundle, paths)
        write(apk, paths)
        assertTrue(samePayload(bundle, apk))
        for (entry in paths) {
            write(apk, paths, entry)
            assertFalse(samePayload(bundle, apk))
            write(apk, paths - entry)
            assertFalse(samePayload(bundle, apk))
        }
        write(apk, paths + "lib/x86/a.so")
        assertFalse(samePayload(bundle, apk))
    }

    @Test
    fun inspectReleaseOrVerifyTheChecks() {
        checkDetectors()
        val output = System.getProperty("audit.output")?.let(::File) ?: return
        val manifest = input("manifest")
        val mapping = input("mapping")
        val usage = mapping.resolveSibling("usage.txt")
        val apk = input("packages").walkTopDown().single { it.extension == "apk" }
        val bundle = input("bundle")
        val artifacts = listOf(bundle, apk, mapping)
        val identity = artifacts.map { it.inputStream().use(::sha256) }
        val measured = input("native").useLines { lines -> lines.single { it.startsWith("bundle sha256=") } }
        check(measured == "bundle sha256=${identity.first()}") { "Measured a different bundle" }
        check(samePayload(bundle, apk)) { "Release libraries or packs differ between bundle and APK" }
        val issues = manifest.inputStream().use { ReleaseManifestAudit.inspect(it, backup) }
        val shrinker = removedCode(usage, mapping) + unsafeLogs(input("sources"))
        val payload = packaged(apk)
        check(identity == artifacts.map { it.inputStream().use(::sha256) }) { "Release changed during audit" }
        val (bundleHash, apkHash, mappingHash) = identity
        output.parentFile?.mkdirs()
        output.writeText(
            """{"manifestFindings":${issues.size},"shrinkerFindings":$shrinker,"apkFindings":$payload,""" +
                """"bundleSha256":"$bundleHash","apkSha256":"$apkHash","mappingSha256":"$mappingHash"}""" + "\n",
        )
        assertTrue(issues.isEmpty(), "Manifest findings $issues")
        assertEquals(NONE, shrinker, "Unexpected release code or logging")
        assertEquals(NONE, payload, "Forbidden packaged content")
    }

    private fun checkDetectors() {
        assertTrue(forbiddenEntry("assets/titles/mini/s1/e01.pack"))
        assertTrue(forbiddenEntry("assets/box.glb"))
        assertFalse(forbiddenEntry("assets/titles/other/s1/e01.pack"))
        assertTrue(forbiddenCode("studio.app.gallery.GalleryKt -> a.b:"))
        assertTrue(forbiddenCode("studio.app.debug.DoctorMenu -> a.b:"))
        assertTrue(forbiddenCode("studio.app.ChatScrollActivity -> b.c:"))
        assertTrue(forbiddenCode("studio.app.CompareActivity -> c.d:"))
        assertFalse(forbiddenCode("studio.app.StudioActivity -> x.y:"))
        assertTrue(unsafeCall("android.util.Log.i(tag, chapter)"))
        assertTrue(unsafeImport("import android.util.Log as AndroidLog"))
        assertTrue(unsafeImport("import android.util.Log.i"))
        assertFalse(unsafeImport("import android.util.Log"))
        assertFalse(unsafeCall("Log.w(LOG_TAG, reason.name)"))
    }

    private fun input(key: String): File = File(requireNotNull(System.getProperty("audit.$key")))

    private fun removedCode(
        usage: File,
        mapping: File,
    ): Int {
        // Usage lists discarded declarations. The mapping lists surviving code, including renamed classes.
        check(usage.isFile && usage.useLines { lines -> lines.any { it.isNotBlank() && !it.startsWith('#') } })
        return mapping.useLines { lines ->
            var classes = NONE
            val found =
                lines.count {
                    if (it.startsWith("studio.") && " -> " in it) classes++
                    forbiddenCode(it)
                }
            check(classes > NONE)
            found
        }
    }

    private fun packaged(apk: File): Int =
        ZipFile(apk).use { zip ->
            requireNotNull(zip.getEntry("classes.dex"))
            requireNotNull(zip.getEntry("AndroidManifest.xml"))
            val entries =
                zip
                    .entries()
                    .asSequence()
                    .filterNot { it.isDirectory }
                    .toList()
            check(entries.any { it.name.endsWith(".pack") })
            entries.count { item ->
                forbiddenEntry(item.name) ||
                    (
                        item.name.endsWith(".dex") &&
                            zip.getInputStream(item).use { dex ->
                                val names = dex.readBytes().toString(Charsets.ISO_8859_1)
                                markers.any(names::contains)
                            }
                    )
            }
        }

    private fun forbiddenCode(line: String): Boolean =
        line.startsWith("studio.") && " -> " in line && development.containsMatchIn(line.substringBefore(" -> "))

    private fun forbiddenEntry(name: String): Boolean =
        name.startsWith("assets/titles/mini/") ||
            name.startsWith("assets/titles/_") ||
            name in fixtures ||
            name.contains("/builders/")

    private fun unsafeLogs(root: File): Int =
        root
            .walkTopDown()
            .onEnter { it.name !in ignored }
            .filter { it.extension == "kt" && production.containsMatchIn(it.invariantSeparatorsPath) }
            .sumOf { file ->
                val text = file.readText()
                val direct = "import android.util.Log" in text
                text.lineSequence().count { line ->
                    unsafeImport(line.trim()) || ((direct || "android.util.Log." in line) && unsafeCall(line.trim()))
                }
            }

    private fun unsafeImport(line: String): Boolean =
        (line.startsWith("import android.util.Log") && line != "import android.util.Log") ||
            line.startsWith("import android.util.*")

    private fun unsafeCall(line: String): Boolean {
        val token = logger.find(line) ?: return false
        val invocation = line.substring(token.range.first).substringBeforeLast(")")
        return !safe.matches(invocation)
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        val backup =
            mapOf(
                "allowBackup" to "true",
                "fullBackupOnly" to "true",
                "backupAgent" to "studio.app.SaveBackupAgent",
                "dataExtractionRules" to "@xml/data_extraction_rules",
                "fullBackupContent" to "@xml/backup_rules",
            )
        val fixtures = setOf("assets/box.glb", "assets/box-front.webp", "assets/box-back.webp")
        val markers =
            setOf(
                "studio.app.action.KILL_TEST",
                "studio.app.action.GALLERY",
                "studio.debug.",
                "studio.app.COMPARE_BENCHMARK",
                "Lstudio/app/StudioDebugApp;",
                "Lstudio/app/debug/",
                "Lstudio/app/gallery/",
                "Lstudio/app/playtest/",
                "Lstudio/app/ChatScrollActivity;",
                "Lstudio/app/CompareActivity;",
            )
        val ignored = setOf("build", "build-logic", ".git", ".gradle", "docs", "titles", "tools")
        val production = Regex("/src/(main|release|main/hub|solo)/kotlin/")
        val development =
            Regex(
                """\.(debug|gallery)\.|StudioDebugApp|playtest|PlaceholderBrief|BriefRenderer|""" +
                    """BenchmarkActivity|studio\.app\.(ChatScrollActivity|CompareActivity)""",
            )
        val logger = Regex("""\bLog\.(?:[diwev]|wtf|println)\(""")
        val safe =
            Regex(
                """Log\.[diwev]\((?:tag, name|LOG_TAG, reason\.name|(?:LOG_TAG|"Studio"|"StudioA11y"|"StudioFx"), (?:issue\.name|"[^"$]*"))""",
            )
    }
}

private fun samePayload(
    bundle: File,
    apk: File,
): Boolean {
    val expected = payloadHashes(bundle, "base/")
    return expected.keys.any { it.endsWith(".so") } && expected == payloadHashes(apk, "")
}

private fun payloadHashes(
    archive: File,
    prefix: String,
): Map<String, String> =
    ZipFile(archive).use { zip ->
        val hashes = mutableMapOf<String, String>()
        for (entry in zip.entries()) {
            val name = entry.name
            if (!name.endsWith(".so") && !name.endsWith(".pack")) continue
            check(name.startsWith(prefix))
            val key = name.removePrefix(prefix)
            check(hashes.put(key, zip.getInputStream(entry).use(::sha256)) == null)
        }
        hashes
    }

private fun sha256(input: InputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    DigestOutputStream(OutputStream.nullOutputStream(), digest).use { input.copyTo(it) }
    return digest.digest().toHexString()
}
