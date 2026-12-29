package studio.buildcheck

import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReleaseClassesTest {
    @get:Rule val temp = TemporaryFolder()

    private fun compile(vararg packages: String): File {
        val root = temp.newFolder()
        val files = packages.map { pkg ->
            val source = root.resolve(pkg.replace('.', '/') + "/Probe.java")
            source.parentFile.mkdirs()
            source.writeText("package $pkg; public class Probe {}")
            source.path
        }
        val compiler = ToolProvider.getSystemJavaCompiler()
        assertEquals(0, compiler.run(null, null, null, "-proc:none", *files.toTypedArray()))
        return root
    }

    private fun mapping(row: String) = temp.newFile().apply {
        writeText("# R8\nsample.device.Main -> a.b:\n    int field -> c\n$row\n")
    }

    private fun rejects(name: String, roots: List<File>, map: File) {
        val failure = assertThrows(IllegalArgumentException::class.java) { checkReleaseClasses(roots, map) }
        assertTrue(failure.message, name in failure.message.orEmpty())
    }

    @Test fun namesCompiledDeveloperClassInSecondRoot() {
        val roots = listOf(compile("sample.device"), compile("sample.dev"))
        rejects("sample.dev.Probe", roots, mapping(""))
    }

    @Test fun namesCompiledClassInsideJar() {
        val root = compile("debug.local")
        val jar = temp.newFile("input.jar")
        val path = "debug/local/Probe.class"
        ZipOutputStream(jar.outputStream()).use {
            it.putNextEntry(ZipEntry(path))
            it.write(root.resolve(path).readBytes())
            it.closeEntry()
        }
        rejects("debug.local.Probe", listOf(jar), mapping(""))
    }

    @Test fun checksOriginalAndSurvivingNamesInR8Output() {
        val roots = listOf(compile("sample.device", "debugger", "sample.faker"))
        checkReleaseClasses(roots, mapping("sample.device.Reader -> a.c:"))
        for (name in listOf("studio.fake.Source", "dev.Tool", "other.debug.Panel")) {
            rejects(name, roots, mapping("$name -> a.c:"))
            rejects(name, roots, mapping("other.Reader -> $name:"))
        }
    }

    @Test fun missingClassEvidenceCannotPass() {
        assertThrows(IOException::class.java) { checkReleaseClasses(listOf(temp.root.resolve("absent")), mapping("")) }
        rejects("Empty release classpath", listOf(temp.newFolder()), mapping(""))
        val roots = listOf(compile("sample.device"))
        rejects("Missing R8", roots, temp.newFile().apply { writeText("# empty\n") })
        rejects("Invalid R8", roots, mapping("studio.fake.Source ->"))
    }
}
