import org.junit.Assert.assertEquals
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
    fun requiresEachReviewedLibraryExactlyOnceOnBothArmAbis() {
        val paths =
            listOf(
                "arm64-v8a/libandroidx.graphics.path.so",
                "armeabi-v7a/libandroidx.graphics.path.so",
                "arm64-v8a/libfilament-jni.so",
                "armeabi-v7a/libfilament-jni.so",
                "arm64-v8a/libfilament-utils-jni.so",
                "armeabi-v7a/libfilament-utils-jni.so",
                "arm64-v8a/libgltfio-jni.so",
                "armeabi-v7a/libgltfio-jni.so",
            )
        assertTrue(nativeInventoryProblems(paths.reversed()).isEmpty())
        for (path in paths) {
            assertEquals(setOf("Missing release library $path"), nativeInventoryProblems(paths - path))
            assertEquals(setOf("Duplicate release library $path"), nativeInventoryProblems(paths + path))
        }
        for (extra in listOf("x86/libandroidx.graphics.path.so", "x86_64/libgltfio-jni.so", "arm64-v8a/libother.so")) {
            assertEquals(setOf("Unexpected release library $extra"), nativeInventoryProblems(paths + extra))
        }
    }

    @Test
    fun rejectsFourKilobytesEvenOnLaterLoadSegment() {
        val failure =
            assertThrows(IllegalArgumentException::class.java) {
                checkNativeElf(elf(true, 16384, 4096), "arm64-v8a")
            }
        assertTrue(failure.message.orEmpty().contains("LOAD alignment 4096"))
    }

    @Test
    fun rejectsOversizedProgramHeadersThatHideAMisalignedLoad() {
        for ((wide, abi) in listOf(true to "arm64-v8a", false to "armeabi-v7a")) {
            val bytes = elf(wide, 16384, 4096).readBytes() + ByteArray(8)
            val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val entrySize = if (wide) 54 else 42
            header.putShort(entrySize, (header.getShort(entrySize) + 4).toShort())
            val failure = assertThrows(IllegalArgumentException::class.java) { checkNativeElf(bytes, abi) }
            assertEquals("invalid ELF program header table", failure.message)
        }
    }

    @Test
    fun requiresEachLoadToHonorItsDeclaredAlignmentBeyondSixteenKilobytes() {
        for ((wide, abi) in listOf(true to "arm64-v8a", false to "armeabi-v7a")) {
            val binary = elf(wide, 16384, 65536)
            val bytes = binary.readBytes()
            val secondAddress = if (wide) 64 + 56 + 16 else 52 + 32 + 8
            val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            header.putInt(secondAddress, 65536)
            checkNativeElf(bytes, abi)
            header.putInt(secondAddress, 16384)
            binary.writeBytes(bytes)
            val failure = assertThrows(IllegalArgumentException::class.java) { checkNativeElf(bytes, abi) }
            assertEquals("LOAD virtual address and offset disagree modulo 65536", failure.message)
            assertThrows(IllegalArgumentException::class.java) { checkNativeElf(binary, abi) }
        }
    }

    @Test
    fun rejectsTruncatedLoadEvenWhenItsHeadersAreAligned() {
        for ((wide, abi) in listOf(true to "arm64-v8a", false to "armeabi-v7a")) {
            val binary = elf(wide, 16384, 16384)
            val bytes = binary.readBytes().copyOf(16385)
            val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val second = if (wide) 64 + 56 else 52 + 32
            header.putInt(second + if (wide) 8 else 4, 16384)
            header.putInt(second + if (wide) 32 else 16, 1)
            header.putInt(second + if (wide) 40 else 20, 1)
            checkNativeElf(bytes, abi)
            val truncated = bytes.copyOf(16384)
            binary.writeBytes(truncated)
            val failure = assertThrows(IllegalArgumentException::class.java) { checkNativeElf(truncated, abi) }
            assertEquals("invalid ELF LOAD file range", failure.message)
            assertThrows(IllegalArgumentException::class.java) { checkNativeElf(binary, abi) }
        }
    }

    @Test
    fun requiresLoadFileBytesToFitInMemoryOnBothArmAbis() {
        for ((wide, abi) in listOf(true to "arm64-v8a", false to "armeabi-v7a")) {
            val binary = elf(wide, 16384)
            val bytes = binary.readBytes()
            val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val memorySize = if (wide) 64 + 40 else 52 + 20
            header.putInt(if (wide) 64 + 32 else 52 + 16, bytes.size)
            header.putInt(memorySize, bytes.size + 1)
            checkNativeElf(bytes, abi)
            header.putInt(memorySize, bytes.size - 1)
            binary.writeBytes(bytes)
            val failure = assertThrows(IllegalArgumentException::class.java) { checkNativeElf(bytes, abi) }
            assertEquals("ELF LOAD file size exceeds memory size", failure.message)
            assertThrows(IllegalArgumentException::class.java) { checkNativeElf(binary, abi) }
        }
    }

    @Test
    fun requiresLoadMemoryToFitTheArmAddressSpace() {
        for ((wide, abi) in listOf(true to "arm64-v8a", false to "armeabi-v7a")) {
            val binary = elf(wide, 16384, 16384)
            val bytes = binary.readBytes()
            val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val second = if (wide) 64 + 56 else 52 + 32
            // Start at the last 16 KB page of the unsigned address space.
            if (wide) header.putLong(second + 16, -16384L) else header.putInt(second + 8, -16384)
            val memorySize = second + if (wide) 40 else 20
            header.putInt(memorySize, 16384)
            binary.writeBytes(bytes)
            checkNativeElf(bytes, abi)
            checkNativeElf(binary, abi)
            header.putInt(memorySize, 16385)
            binary.writeBytes(bytes)
            val failure = assertThrows(IllegalArgumentException::class.java) { checkNativeElf(bytes, abi) }
            assertEquals("ELF LOAD memory range exceeds ABI address space", failure.message)
            assertThrows(IllegalArgumentException::class.java) { checkNativeElf(binary, abi) }
        }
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
