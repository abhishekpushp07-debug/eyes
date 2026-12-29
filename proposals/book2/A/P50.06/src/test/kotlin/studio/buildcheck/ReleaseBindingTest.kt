package studio.buildcheck

import java.io.File
import java.security.MessageDigest
import java.util.HexFormat
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReleaseBindingTest {
    @get:Rule val temp = TemporaryFolder()
    private val bundle get() = temp.root.resolve("app.aab")
    private val packages get() = temp.root.resolve("packages")
    private val apk get() = packages.resolve("app.apk")
    private val mapping get() = temp.root.resolve("mapping.txt")
    private val audit get() = temp.root.resolve("release-audit.json")
    private val roots = mutableListOf<File>()

    private fun compile(pkg: String) {
        val root = temp.newFolder()
        val source = root.resolve(pkg.replace('.', '/') + "/Reader.java")
        source.parentFile.mkdirs()
        source.writeText("package $pkg; public class Reader {}")
        val javac = ToolProvider.getSystemJavaCompiler()
        assertEquals(0, javac.run(null, null, null, "-proc:none", source.path))
        roots.add(root)
    }

    private fun report() {
        fun sha(file: File) = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file.readBytes()))
        audit.writeText(
            """{"manifestFindings":0,"shrinkerFindings":0,"apkFindings":0,""" +
                """"bundleSha256":"${sha(bundle)}","apkSha256":"${sha(apk)}","mappingSha256":"${sha(mapping)}"}""" + "\n"
        )
    }

    @Before fun release() {
        compile("sample.reader")
        mapping.writeText("sample.reader.Reader -> a.c:\n")
        packages.mkdir()
        ZipOutputStream(apk.outputStream()).use { it.finish() }
        ZipOutputStream(bundle.outputStream()).use {
            it.putNextEntry(ZipEntry("BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map"))
            mapping.inputStream().use { input -> input.copyTo(it) }
            it.closeEntry()
        }
        report()
    }

    private fun scan() = checkReleaseInputs(roots, bundle, packages, mapping, audit)

    private fun rejects(text: String) {
        val error = assertThrows(IllegalArgumentException::class.java) { scan() }
        assertTrue(error.message, text in error.message.orEmpty())
    }

    @Test fun cleanNamesCannotHideAnotherBuildsMapEvenWithFreshReport() {
        scan()
        mapping.writeText("sample.reader.Reader -> a.d:\n")
        checkReleaseClasses(roots, mapping)
        rejects("differ")
        report()
        rejects("mapping disagree")
    }

    @Test fun mixedOrAmbiguousArtifactsCannotReuseTheReport() {
        val second = apk.copyTo(packages.resolve("second.apk"))
        rejects("single audited")
        check(second.delete())
        for (artifact in listOf(apk, bundle, mapping)) {
            val bytes = artifact.readBytes()
            artifact.appendText("\n")
            rejects("differ")
            artifact.writeBytes(bytes)
        }
        scan()
    }

    @Test fun failedOrAmbiguousAuditAndMissingMapStopTheScan() {
        val good = audit.readText()
        audit.writeText(good.replace("Findings\":0", "Findings\":1"))
        rejects("differ")
        audit.writeText(good + good)
        rejects("differ")
        apk.copyTo(bundle, overwrite = true)
        report()
        rejects("embedded R8")
    }

    @Test fun alsoUsesTheAdditionalClassRoots() {
        compile("sample.dev")
        rejects("sample.dev.Reader")
    }
}
