package studio.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SizeBudgetTest {
    @get:Rule
    val directory = TemporaryFolder()

    private val pack = "base/assets/episode.pack"
    private val atLimit = MeasuredDownload(8_500_000L, 15_000_000L)

    private fun inspect(
        bundle: File,
        measured: MeasuredDownload,
        packs: Set<String>,
    ): SizeBudget = SizeBudget.inspect(bundle, measured, packs) { it.endsWith(".pack") }

    private fun release(
        packSize: Int,
        paths: Set<String> = releaseNativePaths(),
    ): File {
        val bundle = directory.newFile()
        val entries =
            buildList {
                add(pack to packSize)
                add("base/dex/classes.dex" to 800)
                for (path in paths) add("base/lib/$path" to 100)
                add("base/resources.pb" to 200)
                repeat(9) { add("base/assets/studio-$it" to 100) }
            }
        ZipOutputStream(bundle.outputStream()).use { zip ->
            for ((name, size) in entries) {
                val bytes = ByteArray(size)
                val entry = ZipEntry(name)
                entry.method = ZipEntry.STORED
                entry.size = size.toLong()
                entry.crc = CRC32().apply { update(bytes) }.value
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return bundle
    }

    @Test
    fun enforcesEveryBoundaryAndOnlyCountsArm64Libraries() {
        val budget = inspect(release(60_000), atLimit, setOf(pack))
        assertTrue(budget.failures().isEmpty())
        assertEquals(10, budget.largest.size)
        assertEquals(pack, budget.largest.first().path)
        assertEquals(400L, budget.parts[ReleasePart.NATIVE])
        assertEquals(900L, budget.parts[ReleasePart.STUDIO_ASSETS])
        val over = inspect(release(60_001), atLimit.copy(afterBytes = 15_000_001), setOf(pack))
        assertEquals(3, over.failures().size)
        assertTrue(over.report().contains("60001 $pack"))
    }

    @Test
    fun missingPackCannotBeCountedAsZero() {
        assertThrows(IllegalArgumentException::class.java) {
            inspect(release(100), atLimit, setOf("base/assets/missing.pack"))
        }
    }

    @Test
    fun recognizerCannotChangeTheManifestAfterPackClassification() {
        val manifest = mutableSetOf("base/assets/missing.pack")
        val bundle = release(60_001)
        assertThrows(IllegalArgumentException::class.java) {
            SizeBudget.inspect(bundle, atLimit, manifest) { path ->
                if (path == pack) {
                    manifest.clear()
                    manifest.add(path)
                }
                path.endsWith(".pack")
            }
        }
    }

    @Test
    fun omissionsNonAssetsAndUnrelatedAssetsCannotMasqueradeAsPacks() {
        val bundle = release(100)
        val unrelated = "base/assets/studio-0"
        assertThrows(IllegalArgumentException::class.java) { inspect(bundle, atLimit, setOf(unrelated)) }
        assertThrows(IllegalArgumentException::class.java) { inspect(bundle, atLimit, setOf("base/dex/classes.dex")) }
        assertThrows(IllegalArgumentException::class.java) {
            SizeBudget.inspect(bundle, atLimit, setOf(pack)) { it.endsWith(".pack") || it == unrelated }
        }
    }

    @Test
    fun outerCompressionCannotHideOversizeOrChangedPack() {
        val stage = directory.newFolder()
        val relative = "titles/approved/s1/e01.pack"
        val file = stage.resolve(relative)
        requireNotNull(file.parentFile).mkdirs()
        val bytes = ByteArray(60_001)
        file.writeBytes(bytes)
        val bundle = directory.newFile()
        ZipOutputStream(bundle.outputStream()).use { output ->
            output.putNextEntry(ZipEntry("base/assets/$relative"))
            output.write(bytes)
            output.closeEntry()
        }
        val budget = inspectStaged(bundle, atLimit, stage)
        assertTrue(budget.parts.getValue(ReleasePart.TITLE_PACKS) < 60_000L)
        assertEquals(60_001L, budget.facts(atLimit, 1, 10)["largestEpisodeBytes"])
        assertEquals(1, budget.failures().size)
        bytes[0] = 1
        file.writeBytes(bytes)
        assertThrows(IllegalArgumentException::class.java) { inspectStaged(bundle, atLimit, stage) }
    }

    @Test
    fun nativeEvidenceMustMatchTheWholeBundleAndBothMeasurements() {
        val bundle = release(60_000)
        val measurements = ReleaseAbi.entries.associateWith { atLimit }
        val report = NativeReport.read(bundle, measurements).render()
        assertEquals(atLimit, arm64Measurement(bundle, report))
        for (abi in ReleaseAbi.entries) {
            val row = report.lineSequence().first { it.startsWith("${abi.id} ") }
            val invalid = listOf(report.replace("$row\n", ""), report + "$row\n", report.replace(row, row + "0"))
            for (text in invalid) {
                assertThrows(IllegalArgumentException::class.java) { arm64Measurement(bundle, text) }
            }
        }
        assertThrows(IllegalArgumentException::class.java) { arm64Measurement(release(60_001), report) }
        val other = release(60_000, ReleaseAbi.entries.mapTo(mutableSetOf()) { "${it.id}/libother.so" })
        assertThrows(IllegalArgumentException::class.java) {
            arm64Measurement(other, NativeReport.read(other, measurements).render())
        }
    }

    @Test
    fun releaseRowsAndProfileInventoryAreMandatory() {
        val bundle = release(60_000)
        assertThrows(IllegalArgumentException::class.java) { packagedProfile(bundle) }
        val result = inspect(bundle, atLimit, setOf(pack))
        assertThrows(IllegalArgumentException::class.java) { result.facts(atLimit, 0, 10) }
        assertEquals(60_000L, result.facts(atLimit, 1, 10)["largestEpisodeBytes"])
    }
}
