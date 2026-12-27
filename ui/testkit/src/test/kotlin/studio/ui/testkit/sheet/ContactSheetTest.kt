package studio.ui.testkit.sheet

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ContactSheetTest {
    @get:Rule val folder = TemporaryFolder()
    private val root by lazy { folder.newFolder("checkout").toPath().toRealPath() }
    private val shots by lazy { Files.createDirectories(root.resolve("ui/kit/src/test/snapshots")) }
    private val census = mapOf(MODULE to SCREENS + PAIRS)
    private val frames by lazy {
        List(SCREENS) { index ->
            val light = write("light$index", png(index))
            val dark = if (index < PAIRS) write("dark$index", png(index + SCREENS, alpha = true), NIGHT) else null
            JourneyFrame(MODULE, "<scene> & $index", light, dark)
        }
    }

    private val episode by lazy { Files.createDirectories(root.resolve(EPISODE_FOLDER)) }
    private val report by lazy { root.resolve("app/build/test-results/testDebugUnitTest/TEST-$SUITE.xml") }
    private val args by lazy { arrayOf(root.toString(), "false", TEST_CAPTURE_REVISION) }
    private val passed = """<testcase classname="$SUITE" name="episodeOnePicturesAndLabels"/>"""
    private val names = listOf("lock", "conversation", "proof", "tool", "day", "ending").map { it + NIGHT }

    private fun prepare(): String {
        val folder = Files.createDirectories(root.resolve("docs/book1/screens"))
        val guide =
            frames.map {
                val kind = if (it.dark == null) "single" else "pair"
                val name = it.light.fileName.toString()
                it.dark?.let { path -> Files.move(path, path.resolveSibling(name.replace(DAY, NIGHT))) }
                "Open\t$MODULE\t$name\t$kind\t${it.caption}"
            }
        Files.write(folder.resolve("guide.tsv"), guide)
        Files.createDirectories(root.resolve("app/src/test/snapshots"))
        Files.createDirectories(report.parent)
        Files.write(episode.resolve("complete.txt"), names)
        val lines =
            names.mapIndexed { offset, name ->
                val bytes = png(UNUSED + offset)
                Files.write(episode.resolve(name), bytes)
                val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
                "episodePicture=$name sha256=${hash.toHexString()}"
            }
        val receipt = lines.joinToString("\n", postfix = "\nepisodePictureRevision=$TEST_CAPTURE_REVISION")
        return """<testsuite name="$SUITE">$passed<system-out><![CDATA[$receipt]]></system-out></testsuite>"""
    }

    private fun rejectSheet() = assertFailsWith<IllegalArgumentException> { SheetGenerator.main(args) }

    @Test
    fun completeSheetRequiresAllSixJourneyFramesAndCountsOnlyReferences() {
        val xml = prepare()
        val index = root.resolve("docs/book1/screens/index.html")
        val marker = episode.resolve("complete.txt")
        SheetGenerator.main(arrayOf(root.toString(), "true"))
        assertTrue("run is pending" in Files.readString(root.resolve("ui/testkit/build/reports/screens-preview.html")))
        rejectSheet()
        val sibling = """<testcase classname="$SUITE" name="largeText"><failure/></testcase>"""
        Files.writeString(report, xml.replace(passed, passed + sibling))
        Files.write(marker, names.dropLast(ONE))
        rejectSheet()
        assertFalse(Files.exists(index))
        Files.write(marker, names)
        SheetGenerator.main(args)
        val html = Files.readString(index)
        assertTrue("<td>$MODULE</td><td>${SCREENS + PAIRS}</td>" in html)
        assertEquals(SCREENS + names.size, Regex("<figcaption>").findAll(html).count())
        assertEquals(PAIRS, Regex("class=\"pair\"").findAll(html).count())
        assertFalse("run is pending" in html)
        val first = episode.resolve(names.first())
        Files.write(first, png(UNUSED, metadata = true))
        rejectSheet()
        Files.delete(first)
        rejectSheet()
    }

    @Test
    fun staleReportsCannotCertifyTheCapture() {
        val xml = prepare()
        Files.writeString(report, xml)
        SheetGenerator.main(args)
        val first = xml.lineSequence().first().substringAfter("<![CDATA[")
        val variants =
            listOf(
                xml.replace(passed, passed + passed),
                xml.replaceFirst(SUITE, "Other"),
                xml.replace(TEST_CAPTURE_REVISION, TEST_CAPTURE_REVISION.dropLast(ONE) + "8"),
                xml.replace("classname=\"$SUITE\"", "classname=\"Other\""),
                xml.replace("Labels", "Other"),
                xml.replace("/>", "><skipped/></testcase>"),
                xml.replace("/>", "><failure/></testcase>"),
                xml.replace("/>", "><error/></testcase>"),
                xml.replace(first, "$first\n$first"),
                xml.replace("$first\n", ""),
            )
        for (invalid in variants) {
            Files.writeString(report, invalid)
            rejectSheet()
        }
        for (suffix in listOf(DAY, NIGHT.replace("1.0", "1.3"))) {
            val name = "lock$suffix"
            Files.copy(episode.resolve(names.first()), episode.resolve(name))
            Files.write(episode.resolve("complete.txt"), listOf(name) + names.drop(ONE))
            Files.writeString(report, xml.replace(names.first(), name))
            rejectSheet()
        }
        Files.write(episode.resolve("complete.txt"), names)
        Files.delete(report)
        Files.createSymbolicLink(report, Files.writeString(root.resolve("original.xml"), xml))
        rejectSheet()
    }

    @Test
    fun realRgbAndRgbaStreamsProduceOnlyOfflineEscapedMarkup() {
        val first = frames.first()
        Files.write(first.light, png(ZERO, metadata = true))
        val relative = first.copy(light = root.relativize(first.light))
        val html = ContactSheet.render(root, listOf(relative) + frames.drop(ONE), census)
        assertTrue("&lt;scene&gt; &amp; 0" in html)
        assertFalse("<scene>" in html)
        assertFalse(root.toString() in html)
        assertTrue(Base64.getEncoder().encodeToString(png(ZERO)) in html)
        assertEquals(SCREENS + PAIRS, Regex("data:image/png;base64,").findAll(html).count())
    }

    @Test
    fun requireCaptionedScreensPairedThemesAndConsistentCensus() {
        reject(frames.dropLast(ONE))
        replaceFirst(frames.first().copy(caption = "line\nbreak"))
        replaceFirst(frames.first().copy(caption = "  "))
        replaceFirst(frames.first().copy(dark = null))
        reject(frames, mapOf(MODULE to SCREENS))
        reject(frames, census + ("../invalid" to ONE))
        val otherScale = write("different", png(UNUSED), NIGHT.replace("1.0", "1.3"))
        replaceFirst(frames.first().copy(dark = otherScale))
    }

    @Test
    fun rejectDuplicatePathsCopiesAndTheSameScanlinesWithNewMetadata() {
        val duplicate = frames.first().light
        replaceFirst(frames.first().copy(light = frames.last().light))
        val clone = write("clone", Files.readAllBytes(duplicate))
        val second = frames[ONE]
        reject(listOf(frames.first(), second.copy(light = clone)) + frames.drop(TWO))
        Files.write(clone, png(ZERO, metadata = true))
        reject(listOf(frames.first(), second.copy(light = clone)) + frames.drop(TWO))
    }

    @Test
    fun onlyTheDeclaredModuleAndThemeAreAccepted() {
        val first = frames.first()
        val outside = Files.write(root.resolve("outside$DAY"), png(UNUSED))
        replaceFirst(first.copy(light = outside))
        replaceFirst(first.copy(light = shots.resolve("missing$DAY")))
        replaceFirst(first.copy(light = write("other", png(UNUSED), NIGHT)))
        replaceFirst(first.copy(light = write("wrong", png(UNUSED), ".png")))
        val link = Files.createSymbolicLink(shots.resolve("alias$DAY"), outside)
        replaceFirst(first.copy(light = link))
        val other = first.copy(module = ":ui:other")
        reject(listOf(other) + frames.drop(ONE), census + (other.module to TWO))
    }

    @Test
    fun validateEveryChunkAndRejectExtraData() {
        val good = png(UNUSED)
        rejectBytes(good.copyOfRange(ONE, good.size))
        rejectBytes(good.copyOf(good.size.dec()))
        rejectBytes(good.copyOf().apply { this[lastIndex] = ZERO.toByte() })
        rejectBytes(good + byteArrayOf(ONE.toByte()))
        rejectBytes(signature + header() + header() + imageData() + end)
        rejectBytes(signature + header() + chunk("FAKE", byteArrayOf()) + imageData() + end)
        rejectBytes(signature + header() + end)
    }

    @Test
    fun declaredDimensionsEncodingFiltersAndInflatedSizeMustMatch() {
        rejectBytes(signature + header(width = TWO) + imageData() + end)
        rejectBytes(signature + header(depth = LOW_DEPTH) + imageData() + end)
        rejectBytes(signature + header(interlace = ONE) + imageData() + end)
        rejectBytes(signature + header() + chunk("IDAT", row()) + end)
        rejectBytes(signature + header() + imageData(row(filter = BAD_FILTER)) + end)
        rejectBytes(signature + header() + imageData(row().copyOf(TWO)) + end)
        rejectBytes(signature + header() + imageData(row() + row()) + end)
        val trailing = chunk("IDAT", deflate(row()) + deflate(row()))
        rejectBytes(signature + header() + trailing + end)
    }

    private fun rejectBytes(bytes: ByteArray) {
        Files.write(frames.first().light, bytes)
        reject(frames)
    }

    private fun replaceFirst(frame: JourneyFrame) = reject(listOf(frame) + frames.drop(ONE))

    private fun reject(
        list: List<JourneyFrame>,
        counts: Map<String, Int> = census,
    ) {
        assertFailsWith<IllegalArgumentException> { ContactSheet.render(root, list, counts) }
    }

    private fun write(
        name: String,
        bytes: ByteArray,
        suffix: String = DAY,
    ): Path = Files.write(shots.resolve(name + suffix), bytes)

    private fun png(
        index: Int,
        alpha: Boolean = false,
        metadata: Boolean = false,
    ): ByteArray {
        val rgb = row(index)
        val raw = if (alpha) rgb + OPAQUE.toByte() else rgb
        val note = if (metadata) chunk("tEXt", "Title\u0000Test".encodeToByteArray()) else byteArrayOf()
        return signature + header(alpha = alpha) + note + imageData(raw) + end
    }

    private fun header(
        width: Int = ONE,
        depth: Int = DEPTH,
        interlace: Int = ZERO,
        alpha: Boolean = false,
    ): ByteArray {
        val payload =
            data {
                writeInt(width)
                writeInt(ONE)
                writeByte(depth)
                writeByte(if (alpha) RGBA else RGB)
                writeByte(ZERO)
                writeByte(ZERO)
                writeByte(interlace)
            }
        return chunk("IHDR", payload)
    }

    private fun imageData(raw: ByteArray = row()) = chunk("IDAT", deflate(raw))

    private fun row(
        value: Int = UNUSED,
        filter: Int = ZERO,
    ): ByteArray = byteArrayOf(filter.toByte(), value.toByte(), ZERO.toByte(), ZERO.toByte())

    private fun deflate(raw: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out).use { it.write(raw) }
        return out.toByteArray()
    }

    private fun chunk(
        type: String,
        payload: ByteArray,
    ): ByteArray =
        data {
            val content = type.encodeToByteArray() + payload
            writeInt(payload.size)
            write(content)
            writeInt(CRC32().apply { update(content) }.value.toInt())
        }

    private fun data(write: DataOutputStream.() -> Unit): ByteArray =
        ByteArrayOutputStream().also { DataOutputStream(it).use(write) }.toByteArray()

    private val signature = Base64.getDecoder().decode("iVBORw0KGgo=")
    private val end = chunk("IEND", byteArrayOf())

    private companion object {
        const val SUITE = "studio.app.A11yAuditTest"
        const val MODULE = ":ui:kit"
        const val DAY = "-w1dp-h1dp-notnight-1.0.png"
        const val NIGHT = "-w1dp-h1dp-night-1.0.png"
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        const val SCREENS = 60
        const val PAIRS = 6
        const val RGB = 2
        const val RGBA = 6
        const val LOW_DEPTH = 4
        const val DEPTH = 8
        const val BAD_FILTER = 5
        const val UNUSED = 200
        const val OPAQUE = 255
    }
}
