import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class SizeReportTaskTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun deviceDownloadUsesMaximumAndRejectsUnrecognizedOutput() {
        assertEquals(621L, maximumDownload("MIN,MAX\r\n412,621\r\n"))
        assertThrows(IllegalArgumentException::class.java) { maximumDownload("MIN,MAX\n0,0") }
        assertThrows(IllegalArgumentException::class.java) { maximumDownload("download\n937") }
    }

    @Test
    fun analysisCopyDropsOnlyTitleDataAndInvalidatedSignatures() {
        val bundle = temporary.newFile()
        val base = temporary.newFile()
        val keep = listOf("BundleConfig.pb", "base/assets/font", "base/root/META-INF/notice")
        val entries = keep + listOf("base/assets/titles/example/pack", "base/assets/titles/catalog", "META-INF/APP.SF")
        val original = zip(entries.associateWith { it.toByteArray() })
        bundle.writeBytes(original)
        stripTitles(bundle, base)
        assertArrayEquals(original, bundle.readBytes())
        ZipFile(base).use { source ->
            assertEquals(
                keep,
                source
                    .entries()
                    .asSequence()
                    .map { it.name }
                    .toList(),
            )
        }
    }

    @Test
    fun nestedApkEntriesUseCompressedSizeAndSplitAttribution() {
        val archive = temporary.newFile()
        val names =
            listOf(
                "classes2.dex",
                "lib/arm64-v8a/libxyz.so",
                "resources.arsc",
                "assets/titles/example/archive.bin",
                "assets/titles/catalog.json",
                "AndroidManifest.xml",
            )
        val apk = zip(names.associateWith { ByteArray(1024) })
        archive.writeBytes(zip(mapOf("splits/base.apk" to apk, "toc.pb" to byteArrayOf())))
        val entries = sizeEntries(archive)
        assertEquals(
            listOf("Dex", "Native · libxyz.so", "Resources", "Title · example", "Title catalog", "Other"),
            entries.map { it.category },
        )
        assertEquals(true, entries.all { it.split == "base.apk" && it.bytes in 1L..1023L })
    }

    private fun zip(entries: Map<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }
}
