import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.build.packagedProfile
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.DeflaterOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PackagedProfileTest {
    @get:Rule
    val directory = TemporaryFolder()

    private val paths =
        listOf(
            "BUNDLE-METADATA/com.android.tools.build.profiles/baseline.prof",
            "base/assets/dexopt/baseline.prof",
        )

    @Test
    fun acceptsV010WithATypeOrMethodRuleAtEitherPath() {
        val type = dexProfile(typeRule = true)
        val method = dexProfile(hotMethodRule = true)
        for (path in paths) {
            assertEquals(type.size.toLong(), packagedProfile(bundle(path, type)))
            assertEquals(method.size.toLong(), packagedProfile(bundle(path, method)))
        }
    }

    @Test
    fun rejectsADexRecordWithoutRules() {
        rejectAtEitherPath(dexProfile())
    }

    @Test
    fun rejectsAPositiveDexCountWithoutADexRecord() {
        val forged = profile(byteArrayOf())
        assertEquals(EMPTY_PAYLOAD_PROFILE_BYTES, forged.size)
        rejectAtEitherPath(forged)
    }

    @Test
    fun validMetadataDoesNotExcuseAnEmptyInstalledProfile() {
        val file = directory.newFile()
        ZipOutputStream(file.outputStream()).use { output ->
            for (path in paths) {
                output.putNextEntry(ZipEntry(path))
                output.write(dexProfile(typeRule = path == paths.first()))
                output.closeEntry()
            }
        }
        assertThrows(IllegalArgumentException::class.java) { packagedProfile(file) }
    }

    private fun dexProfile(
        typeRule: Boolean = false,
        hotMethodRule: Boolean = false,
    ): ByteArray {
        val name = "base.apk".encodeToByteArray()
        val types = if (typeRule) ONE_TYPE else NONE
        val hotBytes = if (hotMethodRule) HOT_METHOD_BYTES else NONE
        // The rule index, hot method's inline cache count, and method bitmap can all be zero.
        val records = ByteArray(hotBytes + types * Short.SIZE_BYTES + METHOD_BITMAP_BYTES)
        val payload =
            ByteBuffer
                .allocate(DEX_HEADER_BYTES + name.size + records.size)
                .order(ByteOrder.LITTLE_ENDIAN)
                .putShort(name.size.toShort())
                .putShort(types.toShort())
                .putInt(hotBytes)
                .putInt(DEX_CHECKSUM)
                .putInt(METHOD_IDS)
                .put(name)
                .put(records)
                .array()
        return profile(payload)
    }

    private fun profile(payload: ByteArray): ByteArray {
        val signature = "pro\u0000010\u0000".encodeToByteArray()
        val output = ByteArrayOutputStream()
        DeflaterOutputStream(output).use { it.write(payload) }
        val compressed = output.toByteArray()
        return ByteBuffer
            .allocate(signature.size + Byte.SIZE_BYTES + SIZE_FIELDS * Int.SIZE_BYTES + compressed.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(signature)
            .put(ONE_DEX)
            .putInt(payload.size)
            .putInt(compressed.size)
            .put(compressed)
            .array()
    }

    private fun rejectAtEitherPath(payload: ByteArray) {
        for (path in paths) {
            assertThrows(path, IllegalArgumentException::class.java) { packagedProfile(bundle(path, payload)) }
        }
    }

    private fun bundle(
        path: String,
        payload: ByteArray,
    ): File {
        val file = directory.newFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry(path))
            zip.write(payload)
            zip.closeEntry()
        }
        return file
    }

    private companion object {
        const val DEX_HEADER_BYTES = 2 * Short.SIZE_BYTES + 3 * Int.SIZE_BYTES
        const val HOT_METHOD_BYTES = 2 * Short.SIZE_BYTES
        const val ONE_DEX: Byte = 1
        const val ONE_TYPE = 1
        const val SIZE_FIELDS = 2
        const val NONE = 0
        const val DEX_CHECKSUM = 1
        const val METHOD_IDS = 1
        const val METHOD_BITMAP_BYTES = 1
        const val EMPTY_PAYLOAD_PROFILE_BYTES = 25
    }
}
