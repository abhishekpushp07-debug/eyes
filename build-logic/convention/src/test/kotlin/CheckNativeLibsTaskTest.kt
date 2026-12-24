import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class CheckNativeLibsTaskTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun rejectsFourKilobytesEvenOnLaterLoadSegment() {
        val failure =
            assertThrows(IllegalArgumentException::class.java) {
                checkNativeElf(elf(true, 16384, 4096), "arm64-v8a")
            }
        assertTrue(failure.message.orEmpty().contains("LOAD alignment 4096"))
    }

    @Test
    fun acceptsSixteenKilobytesOnBothArmAbis() {
        checkNativeElf(elf(true, 16384), "arm64-v8a")
        checkNativeElf(elf(false, 16384), "armeabi-v7a")
    }

    @Test
    fun rejectsMismatchedAbiAndMissingLoadSegments() {
        val binary = elf(true, 16384)
        assertThrows(IllegalArgumentException::class.java) { checkNativeElf(binary, "x86_64") }
        assertThrows(IllegalArgumentException::class.java) { checkNativeElf(binary, "armeabi-v7a") }
        assertThrows(IllegalArgumentException::class.java) { checkNativeElf(elf(true), "arm64-v8a") }
    }

    @Test
    fun requiresOnePathLibraryForEachArmAbi() {
        val arm64 = File("arm64-v8a/libandroidx.graphics.path.so")
        val arm32 = File("armeabi-v7a/libandroidx.graphics.path.so")
        checkReleaseInventory(listOf(arm32, arm64))
        val badInventories =
            listOf(
                emptyList(),
                listOf(arm64),
                listOf(arm32),
                listOf(arm64, arm64),
                listOf(arm64, arm32, File("second/arm64-v8a/libandroidx.graphics.path.so")),
                listOf(arm64, arm32, File("arm64-v8a/libother.so")),
                listOf(arm64, File("armeabi-v7a/libother.so")),
                listOf(arm64, File("x86_64/libandroidx.graphics.path.so")),
            )
        for (inventory in badInventories) {
            assertThrows(IllegalArgumentException::class.java) { checkReleaseInventory(inventory) }
        }
    }

    private fun elf(
        wide: Boolean,
        vararg alignments: Int,
    ): File {
        val start = if (wide) 64 else 52
        val size = if (wide) 56 else 32
        val bytes = ByteBuffer.allocate(start + size * alignments.size).order(ByteOrder.LITTLE_ENDIAN)
        bytes.putInt(0, 0x464c457f)
        bytes.put(4, if (wide) 2 else 1)
        bytes.put(5, 1)
        bytes.put(6, 1)
        bytes.putShort(16, 3)
        bytes.putShort(18, if (wide) 183 else 40)
        bytes.putInt(20, 1)
        if (wide) bytes.putLong(32, start.toLong()) else bytes.putInt(28, start)
        bytes.putShort(if (wide) 52 else 40, start.toShort())
        bytes.putShort(if (wide) 54 else 42, size.toShort())
        bytes.putShort(if (wide) 56 else 44, alignments.size.toShort())
        alignments.forEachIndexed { i, align ->
            val offset = start + i * size
            bytes.putInt(offset, 1)
            if (wide) bytes.putLong(offset + 48, align.toLong()) else bytes.putInt(offset + 28, align)
        }
        return temporary.newFile().apply { writeBytes(bytes.array()) }
    }
}
