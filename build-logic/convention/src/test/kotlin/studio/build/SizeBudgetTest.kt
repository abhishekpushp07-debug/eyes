package studio.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.HexFormat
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
        dexByte: Byte = 0,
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
                if (name.endsWith(".dex")) bytes[0] = dexByte
                val entry = ZipEntry(name)
                entry.time = 0L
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
    fun matchingPacksCannotHideStaleMissingOrExtraTitleAssets() {
        val stage = directory.newFolder()
        val bundle = directory.newFile()
        val image = "titles/sample/img/e1/photo.webp"
        val files = listOf("titles/catalog", "titles/sample/index.json", "titles/sample/e1.pack", image)
        ZipOutputStream(bundle.outputStream()).use { zip ->
            for (path in files) {
                val file = stage.resolve(path)
                requireNotNull(file.parentFile).mkdirs()
                file.writeText("ok")
                zip.putNextEntry(ZipEntry("base/assets/$path"))
                zip.write(file.readBytes())
                zip.closeEntry()
            }
        }
        val budget = inspectStaged(bundle, atLimit, stage)
        assertEquals("base/assets/titles/sample/e1.pack", budget.episodes.single().path)
        val media = stage.resolve(image)
        media.writeText("no")
        assertThrows(IllegalArgumentException::class.java) { inspectStaged(bundle, atLimit, stage) }
        media.writeText("ok")
        stage.resolve("titles/sample/new.webp").writeText("ok")
        assertThrows(IllegalArgumentException::class.java) { inspectStaged(bundle, atLimit, stage) }
        assertTrue(stage.resolve("titles/sample/new.webp").delete())
        assertTrue(media.delete())
        assertThrows(IllegalArgumentException::class.java) { inspectStaged(bundle, atLimit, stage) }
    }

    @Test
    fun nativeEvidenceMustMatchTheWholeBundleAndBothMeasurements() {
        val bundle = release(60_000)
        val measurements = ReleaseAbi.entries.associateWith { atLimit }
        val report = NativeReport.read(bundle, measurements).render()
        assertEquals(atLimit, verifiedNativeReport(bundle, report).arm64)
        for (abi in ReleaseAbi.entries) {
            val row = report.lineSequence().first { it.startsWith("${abi.id} ") }
            val changed = row.replace("after=15000000 delta=6500000", "after=15000001 delta=6500001")
            val invalid =
                listOf(
                    report.replace("$row\n", ""),
                    report + "$row\n",
                    report.replace(row, row + "0"),
                    report.replace(row, changed),
                )
            for (text in invalid) {
                assertThrows(IllegalArgumentException::class.java) { verifiedNativeReport(bundle, text) }
            }
        }
        assertThrows(IllegalArgumentException::class.java) { verifiedNativeReport(release(60_001), report) }
        val other = release(60_000, ReleaseAbi.entries.mapTo(mutableSetOf()) { "${it.id}/libother.so" })
        assertThrows(IllegalArgumentException::class.java) {
            verifiedNativeReport(other, NativeReport.read(other, measurements).render())
        }
    }

    @Test
    fun sizeReportIdentifiesBothInputsAndRejectsReplacementDuringInspection() {
        val bundle = release(60_000)
        val evidence = directory.newFile()
        evidence.writeText(NativeReport.read(bundle, ReleaseAbi.entries.associateWith { atLimit }).render())
        val measured = verifiedNativeReport(bundle, evidence.readText())
        val identities = measured.identities(bundle, evidence)
        assertEquals(HexFormat.of().formatHex(bundle.inputStream().use(::sha256)), identities["bundleSha256"])
        assertEquals(HexFormat.of().formatHex(evidence.inputStream().use(::sha256)), identities["nativeSha256"])
        evidence.appendText("\n")
        assertThrows(IllegalStateException::class.java) { measured.identities(bundle, evidence) }
        evidence.writeText(measured.render())
        release(60_000, dexByte = 1).copyTo(bundle, overwrite = true)
        assertThrows(IllegalStateException::class.java) { measured.identities(bundle, evidence) }
    }

    @Test
    fun suppliedBaselineNeedsItsOwnProfile() {
        checkBaselineProfile(null, null)
        val before = release(100)
        val hash = before.bundleHash()
        assertThrows(IllegalArgumentException::class.java) { checkBaselineProfile(before, hash) }
        assertThrows(IllegalStateException::class.java) { checkBaselineProfile(null, hash) }
    }

    @Test
    fun suppliedProfileMustMatchItsOwnDex() {
        // ART 010 with a rule for each DEX. The first CRC32 exceeds Int.MAX_VALUE.
        val profile =
            HexFormat.of().parseHex(
                "70726f0030313000024100000033000000789ce3606064008153c73a6682e8a4c4e254bd" +
                    "c4826c51a8f8e345fd19c8e28ac93989c5c5a9c5467a29a915200900e7d01007",
            )
        val baseline = directory.newFile()
        fun writeBundle(secondaryByte: Byte) {
            ZipOutputStream(baseline.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("base/dex/classes.dex"))
                zip.write(ByteArray(100))
                zip.putNextEntry(ZipEntry("base/dex/classes2.dex"))
                zip.write(ByteArray(800).apply { this[0] = secondaryByte })
                zip.putNextEntry(ZipEntry("BUNDLE-METADATA/com.android.tools.build.profiles/baseline.prof"))
                zip.write(profile)
            }
        }
        writeBundle(0)
        checkBaselineProfile(baseline, baseline.bundleHash())
        writeBundle(1)
        assertThrows(IllegalArgumentException::class.java) { checkBaselineProfile(baseline, baseline.bundleHash()) }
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
