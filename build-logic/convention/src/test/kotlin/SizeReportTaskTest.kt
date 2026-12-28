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
        assertEquals(MAX_DOWNLOAD, maximumDownload("MIN,MAX\r\n412,621\r\n"))
        assertEquals(MAX_DOWNLOAD, maximumDownload("MAX,MIN\n120,90\n621,412\n88,50"))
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
        val apk = zip(names.associateWith { ByteArray(UNCOMPRESSED) })
        archive.writeBytes(zip(mapOf("splits/base.apk" to apk, "toc.pb" to byteArrayOf())))
        val entries = sizeEntries(archive)
        assertEquals(
            listOf("Dex", "Native · libxyz.so", "Resources", "Title · example", "Title catalog", "Other"),
            entries.map { it.category },
        )
        val compressed = MIN_COMPRESSED until UNCOMPRESSED.toLong()
        assertEquals(true, entries.all { it.split == "base.apk" && it.bytes in compressed })
    }

    @Test
    fun fontInventoryIncludesSmallFilesAcrossSplits() {
        val archive = temporary.newFile()
        val names = List(LARGE_FILES) { "large$it" }
        val large = names.associateWith { ByteArray(UNCOMPRESSED) { it.toByte() } }
        val base = zip(large + ("assets/feature.json" to "true\r\n".toByteArray()))
        val files =
            mapOf(
                "assets/tiny.TtF" to byteArrayOf(),
                "res/font-v26/a.xml" to byteArrayOf(),
                "assets/legacy" to "true\u0000\u0001\u0000\u0010".toByteArray(),
                "assets/other.bin" to "ttcf".toByteArray(),
                "assets/a" to "\u0000\u0001\u0000\u0000\u0000\u0001".toByteArray(),
                "assets/note.ttf.txt" to byteArrayOf(),
            )
        archive.writeBytes(zip(mapOf("base.apk" to base, "more.APK" to zip(files))))
        val entries = sizeEntries(archive)
        val clean = entries.filter { it.split == "base.apk" }
        val report = markdown(listOf(Measurement("arm64-v8a", MAX_DOWNLOAD, MAX_DOWNLOAD, entries)))
        assertEquals(true, "Font candidates: 5" in report)
        for (name in files.keys - "assets/note.ttf.txt") {
            assertEquals(true, "| more.APK | $name |" in report)
        }
        archive.writeBytes(zip(mapOf("base.apk" to base, "empty.apk" to byteArrayOf())))
        assertThrows(IllegalStateException::class.java) { sizeEntries(archive) }
        val other = markdown(listOf(Measurement("armeabi-v7a", MAX_DOWNLOAD, MAX_DOWNLOAD, clean)))
        assertEquals(true, "Font candidates: 0" in other)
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

    private companion object {
        const val LARGE_FILES = 12
        const val MAX_DOWNLOAD = 621L
        const val UNCOMPRESSED = 1024
        const val MIN_COMPRESSED = 1L
    }
}
