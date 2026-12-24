package studio.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class NativeReportTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val sizes = ReleaseAbi.entries.associateWith { MeasuredDownload(8_500_000L, 15_000_000L) }

    private fun bundle(vararg abis: String): File =
        archive(abis.map { "base/lib/$it/libsample.so" } + listOf("base/assets/rigs/desk.ktx", "base/dex/classes.dex"))

    private fun archive(paths: List<String>): File {
        val file = temporary.newFile()
        ZipOutputStream(file.outputStream()).use { archive ->
            for (path in paths) {
                archive.putNextEntry(ZipEntry(path))
                archive.write(ByteArray(1024))
                archive.closeEntry()
            }
        }
        return file
    }

    @Test
    fun entryBytesAreSeparateFromDownloadMeasurements() {
        val file = bundle("armeabi-v7a", "arm64-v8a")
        val report = NativeReport.read(file, sizes)
        report.checkBudgets()
        assertEquals(0L, report.stackHeadroom)
        assertEquals(0L, report.baseHeadroom)
        assertEquals(2, report.libraries.size)
        ZipFile(file).use {
            val actual = it.getEntry("base/assets/rigs/desk.ktx").compressedSize
            assertEquals(actual, report.rigs.values.single())
        }
        assertTrue(report.render().contains("delta=6500000"))
        val over = sizes + (ReleaseAbi.ARM64 to MeasuredDownload(8_499_999L, 15_000_000L))
        assertThrows(IllegalStateException::class.java) { NativeReport.read(file, over).checkBudgets() }
    }

    @Test
    fun rejectsMissingMeasurementsAndEmulatorArchitecture() {
        val arm = bundle("arm64-v8a")
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(arm, sizes) }
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(arm, emptyMap()) }
        val x86 = bundle("arm64-v8a", "armeabi-v7a", "x86_64")
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(x86, sizes) }
    }

    @Test
    fun requiresSameModuleAndLibrarySetAcrossArchitectures() {
        val arm = "base/lib/arm64-v8a/libsample.so"
        val wrongModule = "feature/lib/armeabi-v7a/libsample.so"
        val wrongName = "base/lib/armeabi-v7a/libother.so"
        for (counterpart in listOf(wrongModule, wrongName)) {
            val file = archive(listOf(arm, counterpart))
            assertThrows(IllegalArgumentException::class.java) { NativeReport.read(file, sizes) }
        }
    }
}
