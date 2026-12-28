import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipOutputStream.ENDCOM
import java.util.zip.ZipOutputStream.ENDHDR
import java.util.zip.ZipOutputStream.ENDOFF
import java.util.zip.ZipOutputStream.ENDSIG
import java.util.zip.ZipOutputStream.ENDSIZ
import java.util.zip.ZipOutputStream.ENDSUB
import java.util.zip.ZipOutputStream.ENDTOT

private const val START = 0
private const val MAX_FIELD = 0xffff
private const val ZIP64_LOCATOR = 0x07064b50
private const val ZIP64_END = 0x06064b50
private const val LOCATOR_BYTES = 20
private const val LOCATOR_POINTER = 8
private const val ZIP64_DISK_COUNT = 24
private const val ZIP64_TOTAL_COUNT = 32

// ZipFile can silently recount a directory whose advertised number of entries is too small.
internal fun File.checkDirectoryCounts(observed: Int) {
    RandomAccessFile(this, "r").use { file ->
        val tail = ByteArray(minOf(file.length(), (ENDHDR + MAX_FIELD + LOCATOR_BYTES).toLong()).toInt())
        file.seek(file.length() - tail.size)
        file.readFully(tail)
        val bytes = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)

        fun field(offset: Int) = bytes.getShort(offset).toUShort().toInt()
        val end =
            (tail.size - ENDHDR downTo START).firstOrNull {
                bytes.getInt(it).toLong() == ENDSIG && it + ENDHDR + field(it + ENDCOM) == tail.size
            } ?: error("Missing ZIP end in $name")
        val locator = end - LOCATOR_BYTES
        val extended = bytes.hasZip64End(end, file.length() - tail.size + end)
        for (offset in listOf(ENDSUB, ENDTOT)) {
            val count = field(end + offset)
            check(count == observed || (extended && count == MAX_FIELD)) { "Invalid ZIP counts in $name" }
        }
        if (extended) file.checkZip64(bytes.getLong(locator + LOCATOR_POINTER), observed)
    }
}

// A classic directory can itself end with a comment resembling the ZIP64 locator.
private fun ByteBuffer.hasZip64End(
    end: Int,
    offset: Long,
): Boolean {
    val directoryEnd = getInt(end + ENDOFF).toUInt().toLong() + getInt(end + ENDSIZ).toUInt().toLong()
    return directoryEnd != offset && end >= LOCATOR_BYTES && getInt(end - LOCATOR_BYTES) == ZIP64_LOCATOR
}

private fun RandomAccessFile.checkZip64(
    offset: Long,
    observed: Int,
) {
    val bytes = ByteBuffer.allocate(ZIP64_TOTAL_COUNT + Long.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    seek(offset)
    readFully(bytes.array())

    check(bytes.getInt(START) == ZIP64_END) { "Missing ZIP64 end" }
    val count = observed.toLong()
    check(bytes.getLong(ZIP64_DISK_COUNT) == count && bytes.getLong(ZIP64_TOTAL_COUNT) == count) {
        "Invalid ZIP64 counts"
    }
}
