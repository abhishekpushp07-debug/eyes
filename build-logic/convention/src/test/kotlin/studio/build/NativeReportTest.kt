package studio.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.HexFormat
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class NativeReportTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val sizes = ReleaseAbi.entries.associateWith { MeasuredDownload(BEFORE_AT_LIMIT, AFTER_AT_LIMIT) }

    private val before = ReleaseAbi.entries.map { "base/lib/${it.id}/libandroidx.graphics.path.so" }

    private fun bundle(vararg abis: String): File =
        archive(abis.map { "base/lib/$it/libsample.so" } + listOf("base/assets/rigs/desk.ktx", "base/dex/classes.dex"))

    private fun archive(
        paths: List<String>,
        content: (String) -> ByteArray = { ByteArray(ENTRY_BYTES) },
    ): File {
        val file = temporary.newFile()
        ZipOutputStream(file.outputStream()).use { archive ->
            for (path in paths) {
                archive.putNextEntry(ZipEntry(path))
                archive.write(content(path))
                archive.closeEntry()
            }
        }
        return file
    }

    @Test
    fun bindsBothArmMeasurementsToTheSelectedBaseline() {
        val pack = "base/assets/titles/sample/1.pack"
        val bundle = archive(releaseNativePaths().map { "base/lib/$it" } + pack)
        val previous = archive(before + pack)
        val other = archive(before + pack + "base/resources.pb")
        val historical = NativeReport.read(bundle, sizes).render()
        val paired = NativeReport.read(bundle, sizes, previous).render()
        val digest = HexFormat.of().formatHex(previous.inputStream().use(::sha256))
        assertTrue(historical.contains("baseline historical phase=23"))
        assertTrue(paired.contains("baseline measured sha256=$digest"))
        assertEquals(sizes, verifiedNativeReport(bundle, paired, previous).downloads)
        assertThrows(IllegalArgumentException::class.java) { verifiedNativeReport(bundle, paired) }
        assertThrows(IllegalArgumentException::class.java) { verifiedNativeReport(bundle, historical, previous) }
        assertThrows(IllegalArgumentException::class.java) { verifiedNativeReport(bundle, paired, other) }
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(bundle, sizes, bundle) }
        val missing = archive(before + "base/resources.pb")
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(bundle, sizes, missing) }
    }

    @Test
    fun rejectsChangedPackBytesAtTheSamePathAndLength() {
        val pack = "base/assets/titles/sample/1.pack"
        val release = archive(releaseNativePaths().map { "base/lib/$it" } + pack)
        val changed = archive(before + pack) { ByteArray(ENTRY_BYTES) { Byte.MAX_VALUE } }
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(release, sizes, changed) }
    }

    @Test
    fun rejectsEmptyOrMisplacedPackSelections() {
        val libraries = releaseNativePaths().map { "base/lib/$it" }
        val missing = archive(before + "base/resources.pb")
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(archive(libraries), sizes, missing) }
        val pack = "base/assets/titles/sample/1.pack"
        val release = archive(libraries + pack)
        val extra = archive(before + pack + "feature/assets/titles/sample/2.pack")
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(release, sizes, extra) }
    }

    @Test
    fun rejectsMatchingNoncanonicalPackPaths() {
        val libraries = releaseNativePaths().map { "base/lib/$it" }
        val root = "base/assets/titles/"
        val valid = root + "sample/s1/e01.pack"
        val previous = archive(before + valid)
        assertEquals(sizes, NativeReport.read(archive(libraries + valid), sizes, previous).downloads)
        val invalid =
            listOf(
                "sample/../x.pack",
                "sample/./x.pack",
                "sample//x.pack",
                "sample/a\\x.pack",
                "x.pack",
                "sample/s1/.pack",
            )
        for (path in invalid) {
            val packs = listOf(valid, root + path)
            val failure =
                assertThrows(path, IllegalArgumentException::class.java) {
                    NativeReport.read(archive(libraries + packs), sizes, archive(before + packs))
                }
            assertEquals("Unexpected pack path", failure.message)
        }
    }

    @Test
    fun rejectsMismatchedPre3dNativeInventory() {
        val pack = "base/assets/titles/sample/1.pack"
        val release = archive(releaseNativePaths().map { "base/lib/$it" } + pack)
        val extra = "base/lib/arm64-v8a/libother.so"
        val emulator = "base/lib/x86_64/libandroidx.graphics.path.so"
        for (paths in listOf(emptyList(), before.take(1), before.takeLast(1), before + extra, before + emulator)) {
            val previous = archive(paths + pack)
            assertThrows(IllegalArgumentException::class.java) {
                prepareNativeBaseline(previous, temporary.newFile(), temporary.newFile())
            }
            assertThrows(IllegalArgumentException::class.java) { NativeReport.read(release, sizes, previous) }
        }
    }

    private fun pathElf(wide: Boolean): ByteArray {
        val header = if (wide) 64 else 52
        val segment = if (wide) 56 else 32
        val bytes = ByteBuffer.allocate(header + segment).order(ByteOrder.LITTLE_ENDIAN)
        bytes.putInt(0, 0x464c457f)
        bytes.put(4, if (wide) 2 else 1)
        bytes.put(5, 1)
        bytes.put(6, 1)
        bytes.putShort(16, 3)
        bytes.putShort(18, if (wide) 183 else 40)
        bytes.putInt(20, 1)
        if (wide) bytes.putLong(32, header.toLong()) else bytes.putInt(28, header)
        bytes.putShort(if (wide) 52 else 40, header.toShort())
        bytes.putShort(if (wide) 54 else 42, segment.toShort())
        bytes.putShort(if (wide) 56 else 44, 1)
        bytes.putInt(header, 1)
        if (wide) bytes.putLong(header + 48, 16_384L) else bytes.putInt(header + 28, 16_384)
        return bytes.array()
    }

    @Test
    fun checksTheActualArmAbiOfEachPre3dLibrary() {
        val output = temporary.newFile()
        val binary = temporary.newFile()
        val arm64 = "base/lib/arm64-v8a/libandroidx.graphics.path.so"
        prepareNativeBaseline(archive(before) { pathElf(it == arm64) }, output, binary)
        for (wrong in before) {
            val bundle = archive(before) { pathElf(wrong != arm64) }
            val failure =
                assertThrows(IllegalStateException::class.java) { prepareNativeBaseline(bundle, output, binary) }
            assertEquals("$wrong: ELF class does not match ABI", failure.message)
        }
    }

    @Test
    fun rejectsRendererLibrariesInThePre3dDownloadBaseline() {
        val output = temporary.newFile()
        for (library in listOf("libfilament-jni.so", "libfilament-utils-jni.so", "libgltfio-jni.so")) {
            val path = "base/lib/armeabi-v7a/$library"
            val baseline = archive(before + path)
            val failure =
                assertThrows(IllegalArgumentException::class.java) {
                    prepareNativeBaseline(baseline, output, temporary.newFile())
                }
            assertTrue(failure.message.orEmpty().contains(path))
        }
    }

    @Test
    fun entryBytesAreSeparateFromDownloadMeasurements() {
        val file = bundle("armeabi-v7a", "arm64-v8a")
        val report = NativeReport.read(file, sizes)
        report.checkBudgets()
        assertEquals(NO_HEADROOM, report.stackHeadroom)
        assertEquals(NO_HEADROOM, report.baseHeadroom)
        assertEquals(ARM_SAMPLE_LIBRARIES, report.libraries.size)
        ZipFile(file).use {
            val actual = it.getEntry("base/assets/rigs/desk.ktx").compressedSize
            assertEquals(actual, report.rigs.values.single())
        }
        assertTrue(report.render().contains("delta=6500000"))
        val over = sizes + (ReleaseAbi.ARM64 to MeasuredDownload(BEFORE_AT_LIMIT.dec(), AFTER_AT_LIMIT))
        assertThrows(IllegalStateException::class.java) { NativeReport.read(file, over).checkBudgets() }
    }

    @Test
    fun rejectsMissingMeasurementsAndEmulatorArchitecture() {
        val arm = bundle("arm64-v8a")
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(arm, sizes) }
        assertThrows(IllegalArgumentException::class.java) { NativeReport.read(arm, emptyMap()) }
        val x86 = bundle("arm64-v8a", "armeabi-v7a", "x86_64")
        val failure = assertThrows(IllegalArgumentException::class.java) { NativeReport.read(x86, sizes) }
        assertEquals("Unexpected release ABI", failure.message)
    }

    @Test
    fun rejectsMisplacedLibrariesEvenWithTheFullReleaseInventory() {
        val libraries = releaseNativePaths().map { "base/lib/$it" }
        val rig = "base/assets/rigs/desk.ktx"
        val symbols = "BUNDLE-METADATA/com.android.tools.build.debugsymbols/arm64-v8a/libgltfio-jni.so.sym"
        val paths = libraries + rig + symbols
        val report = NativeReport.read(archive(paths), sizes)
        assertEquals(libraries.toSet(), report.libraries.keys)
        assertEquals(setOf(rig), report.rigs.keys)
        val misplaced =
            listOf(
                "base/assets/rigs/libgltfio-jni.so",
                "base/assets/rigs/libsample\nextra.so",
                "base/root/lib/x86_64/libgltfio-jni.so",
                "base/lib/arm64-v8a/nested/libgltfio-jni.so",
            )
        for (path in misplaced) {
            val file = archive(paths + path)
            val failure = assertThrows(path, IllegalArgumentException::class.java) { NativeReport.read(file, sizes) }
            assertEquals("Unexpected native release path", failure.message)
        }
    }

    @Test
    fun requiresSameModuleAndLibrarySetAcrossArchitectures() {
        val arm = "base/lib/arm64-v8a/libsample.so"
        val wrongModule = "feature/lib/armeabi-v7a/libsample.so"
        val wrongName = "base/lib/armeabi-v7a/libother.so"
        for (counterpart in listOf(wrongModule, wrongName)) {
            val file = archive(listOf(arm, counterpart))
            val failure = assertThrows(IllegalArgumentException::class.java) { NativeReport.read(file, sizes) }
            assertEquals("Native inventory mismatch in armeabi-v7a", failure.message)
        }
    }

    private companion object {
        const val BEFORE_AT_LIMIT = 8_500_000L
        const val AFTER_AT_LIMIT = 15_000_000L
        const val NO_HEADROOM = 0L
        const val ARM_SAMPLE_LIBRARIES = 2
        const val ENTRY_BYTES = 1024
    }
}
