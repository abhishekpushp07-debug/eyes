import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BundleCheckTaskTest {
    @get:Rule val temp = TemporaryFolder()
    private fun manifest(unit: String) = "$unit/manifest/AndroidManifest.xml"
    private val files = linkedMapOf(manifest("base") to "installed")
    private val cuts = listOf("a1", "a2", "b1", "b2").map { name ->
        val base = name.endsWith("1")
        val module = if (base) "base" else name
        if (!base) files[manifest(name)] = "on-demand"
        files["$module/assets/$name/unit.bin"] = name
        val hash = MessageDigest.getInstance("SHA-256").digest(name.encodeToByteArray()).toHexString()
        DeliveryCut(name, base, mapOf("unit.bin" to hash))
    }

    private fun run(bytes: Long = 18_000_000, expected: List<DeliveryCut> = cuts) {
        val archive = temp.newFile()
        ZipOutputStream(archive.outputStream()).use { out ->
            for ((name, data) in files) {
                out.putNextEntry(ZipEntry(name))
                out.write(data.encodeToByteArray())
                out.closeEntry()
            }
        }
        bundleCheck(archive, expected, bytes, { it.decodeToString() == "on-demand" }) { name ->
            name.lowercase().split('/').any { it in listOf("builders", "brief", "sidecar") }
        }
    }

    @Test fun twoSyntheticCataloguesAndBudget() {
        run()
        check(runCatching { run(18_000_001) }.exceptionOrNull()?.message == "base download")
        check(runCatching { run(expected = cuts + List(100) { cuts[1] }) }.exceptionOrNull()?.message == "pack count")
    }

    @Test fun misplacedPayloadNamesTheFile() {
        val wrong = "base/assets/a2/unit.bin"
        files[wrong] = files.remove("a2/assets/a2/unit.bin")!!
        check(runCatching { run() }.exceptionOrNull()?.message == wrong)
    }

    @Test fun missingChangedOrUnexpectedEntriesAndWrongMode() {
        for ((name, replacement) in listOf("a2/assets/a2/unit.bin" to null, "base/assets/a1/unit.bin" to "x",
            manifest("b2") to "installed", "base/assets/sidecar/x" to "x", "base/assets/brief/x" to "x",
            "base/builders/y" to "x", "other/assets/a" to "x", "base/assets/../bad" to "x")) {
            val old = files.remove(name)
            if (replacement != null) files[name] = replacement
            check(runCatching { run() }.exceptionOrNull()?.message == name)
            files.remove(name)
            if (old != null) files[name] = old
        }
    }
}
