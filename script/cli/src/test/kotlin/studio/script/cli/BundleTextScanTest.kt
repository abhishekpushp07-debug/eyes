package studio.script.cli

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal class BundleTextScanTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val marker = "Å".repeat(HALF) + " " + "Z".repeat(HALF)
    private val scanner = BundleTextScan(sequenceOf("short", marker))

    private fun archive(
        bytes: ByteArray,
        name: String = ENTRY,
    ): File {
        val file = temporary.newFile()
        ZipOutputStream(file.outputStream()).use {
            it.putNextEntry(ZipEntry("assets/empty"))
            it.closeEntry()
            it.putNextEntry(ZipEntry(name))
            it.write(bytes)
            it.closeEntry()
        }
        return file
    }

    @Test
    fun scansBinaryAcrossChunksAndReportsOnlyLocation() {
        val payload = marker.lowercase().replace(" ", "\t \r\n").encodeToByteArray()
        val hits = scanner.inspect(archive(ByteArray(PREFIX) + payload))
        assertEquals(listOf(BundleHit(ENTRY, PREFIX.toLong())), hits)
        assertFalse(hits.toString().contains(marker, ignoreCase = true))
    }

    @Test
    fun handlesBothByteOrdersAndSurrogateOffsets() {
        val marker = "😀".repeat(CODEPOINTS)
        val unicode = BundleTextScan(sequenceOf(marker))
        for (encoding in listOf(Charsets.UTF_16BE, Charsets.UTF_16LE, Charsets.UTF_8)) {
            val bytes = ByteArray(UNALIGNED) + marker.toByteArray(encoding)
            assertEquals(UNALIGNED.toLong(), unicode.firstHit(bytes.inputStream()))
        }
    }

    @Test
    fun modifiedUtf8InDexKeepsTheFirstByteOfTheSurrogatePair() {
        val note = "😀" + "Mixed case text in a compiled string" + "🎬"
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { it.writeUTF(note.uppercase()) }
        val scanner = BundleTextScan(sequenceOf(note))
        val offset = PREFIX - Short.SIZE_BYTES
        val payload = ByteArray(offset) + bytes.toByteArray()
        assertEquals(listOf(BundleHit(ENTRY, PREFIX.toLong())), scanner.inspect(archive(payload)))
    }

    @Test
    fun modifiedUtf8NullAcrossReadsKeepsTheDexStringOffset() {
        val note = "A\u0000" + marker
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { it.writeUTF(note) }
        val start = PREFIX.dec()
        val payload = ByteArray(start - Short.SIZE_BYTES) + bytes.toByteArray()
        val scanner = BundleTextScan(sequenceOf(note))
        assertEquals(listOf(BundleHit(ENTRY, start.toLong())), scanner.inspect(archive(payload)))
    }

    @Test
    fun isolatedHighSurrogateCannotSwallowTheNextDexString() {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { it.writeUTF("\uD800" + marker) }
        val offset = DEFAULT_BUFFER_SIZE - Short.SIZE_BYTES - SURROGATE_BYTES
        val payload = ByteArray(offset) + bytes.toByteArray()
        assertEquals(DEFAULT_BUFFER_SIZE.toLong(), scanner.firstHit(payload.inputStream()))
    }

    @Test
    fun sensitiveEntryNamesCannotLeakIntoTheReport() {
        val hits = scanner.inspect(archive(marker.encodeToByteArray(), marker))
        assertFalse(hits.isEmpty())
        assertFalse(hits.toString().contains(marker, ignoreCase = true))
    }

    @Test
    fun cleanInputAndShortStringsDoNotMatch() {
        val bytes = "short".repeat(CODEPOINTS).encodeToByteArray()
        assertEquals(emptyList<BundleHit>(), scanner.inspect(archive(bytes)))
        assertThrows(IllegalArgumentException::class.java) { BundleTextScan(sequenceOf("short")) }
    }

    private companion object {
        const val ENTRY = "base/dex/classes.dex"
        const val HALF = 12
        const val CODEPOINTS = 24
        const val SURROGATE_BYTES = 3
        const val UNALIGNED = 7
        const val PREFIX = DEFAULT_BUFFER_SIZE - 1
    }
}
