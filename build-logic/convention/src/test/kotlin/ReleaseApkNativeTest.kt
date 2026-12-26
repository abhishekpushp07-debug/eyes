import ReleaseArchiveFixture.archive
import ReleaseArchiveFixture.payloads
import ReleaseArchiveFixture.writeArchive
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ReleaseApkNativeTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val packagesDir by lazy { temp.newFolder("packages") }
    private val assets = archive(mapOf("island" to payloads("island"))).mapKeys { "assets/titles/${it.key}" }
    private val task by lazy {
        val project = ProjectBuilder.builder().withProjectDir(temp.root).build()
        project.tasks.register("inspectApk", CheckReleaseContentsTask::class.java).get().apply {
            packages.set(packagesDir)
            mapping.set(temp.newFile("mapping"))
            seed.set(temp.root.resolve("seed").apply { writeText("harbour") })
            template.set(temp.root.resolve("template").apply { writeText("id = \"starter\"") })
            requestedTitles.set(setOf("island"))
        }
    }

    @Test
    fun acceptsApprovedArmLibrariesInTheFinalApk() {
        writeArchive(packagesDir.resolve("first.apk"), assets + mapOf(ARM32_PATH to elf(EM_ARM), ARM64_PATH to elf()))
        task.inspect()
    }

    @Test
    fun namesTheLibraryWithAMisalignedSecondLoadInTheSecondApk() {
        writeArchive(packagesDir.resolve("first.apk"), assets + (ARM64_PATH to elf()))
        val failure = reject(ARM64_PATH, elf(secondAlignment = SMALL_PAGE))
        val message = failure.message.orEmpty()
        assertTrue(message, LIBRARY in message && "LOAD alignment $SMALL_PAGE" in message)
    }

    @Test
    fun rejectsAnArm64HeaderWithTheWrongMachine() {
        reject(ARM64_PATH, elf(EM_ARM, wide = true))
    }

    @Test
    fun rejectsUnexpectedAbiNameAndLocation() {
        reject("lib/x86/$LIBRARY", elf(EM_386))
        reject("lib/arm64-v8a/libother.so", elf())
        reject("native/arm64-v8a/$LIBRARY", elf())
    }

    private fun reject(
        path: String,
        binary: ByteArray,
    ): GradleException {
        writeArchive(packagesDir.resolve("second.apk"), assets + (path to binary))
        return assertThrows(path, GradleException::class.java) { task.inspect() }
    }
}

private const val LIBRARY = "libgltfio-jni.so"
private const val ARM32_PATH = "lib/armeabi-v7a/$LIBRARY"
private const val ARM64_PATH = "lib/arm64-v8a/$LIBRARY"
private const val PAGE = 16_384
private const val SMALL_PAGE = 4_096
private const val EM_ARM: Short = 40
private const val EM_AARCH64: Short = 183
private const val EM_386: Short = 3
private const val ELF_MAGIC = 0x464c457f
private const val ELF32: Byte = 1
private const val ELF64: Byte = 2
private const val IDENT_BYTES = 16
private const val ET_DYN: Short = 3
private const val HEADER32 = 52
private const val HEADER64 = 64
private const val SIZE_FIELDS = 6 * Short.SIZE_BYTES
private const val SEGMENT32 = 32
private const val SEGMENT64 = 56
private const val PT_LOAD = 1
private const val ENDIAN_LITTLE: Byte = 1
private const val CURRENT_VERSION = 1

/** Minimal little-endian ELF headers with two LOAD entries and zero offsets and addresses. */
private fun elf(
    machine: Short = EM_AARCH64,
    wide: Boolean = machine == EM_AARCH64,
    secondAlignment: Int = PAGE,
): ByteArray {
    val header = if (wide) HEADER64 else HEADER32
    val entry = if (wide) SEGMENT64 else SEGMENT32
    val word = if (wide) Long.SIZE_BYTES else Int.SIZE_BYTES
    val loads = intArrayOf(PAGE, secondAlignment)
    val bytes = ByteBuffer.allocate(header + entry * loads.size).order(ByteOrder.LITTLE_ENDIAN)
    bytes
        .putInt(ELF_MAGIC)
        .put(if (wide) ELF64 else ELF32)
        .put(ENDIAN_LITTLE)
        .put(CURRENT_VERSION.toByte())
    bytes
        .position(IDENT_BYTES)
        .putShort(ET_DYN)
        .putShort(machine)
        .putInt(CURRENT_VERSION)
    bytes.putInt(bytes.position() + word, header)
    bytes.position(header - SIZE_FIELDS)
    bytes.putShort(header.toShort()).putShort(entry.toShort()).putShort(loads.size.toShort())
    loads.forEachIndexed { index, alignment ->
        val start = header + entry * index
        bytes.putInt(start, PT_LOAD)
        bytes.putInt(start + entry - word, alignment)
    }
    return bytes.array()
}
