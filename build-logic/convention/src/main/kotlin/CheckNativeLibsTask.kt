import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import studio.build.releaseNativePaths
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

class StudioNativeLibsPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.withPlugin("com.android.application") {
            val android = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
            android.onVariants(android.selector().withBuildType("release")) { variant ->
                val suffix = variant.name.replaceFirstChar { it.uppercase() }
                // ABI filters run after the merge. Keep the two emulator copies of
                // AndroidX Path out of the release merge so the check sees exactly
                // the ARM JNI that will ship. Other libraries get no exemption.
                for (arch in listOf("x86", "x86_64")) {
                    variant.packaging.jniLibs.excludes
                        .add("**/$arch/libandroidx.graphics.path.so")
                }
                val merged = variant.artifacts.get(SingleArtifact.MERGED_NATIVE_LIBS)
                val check =
                    project.tasks.register("checkNativeLibs$suffix", CheckNativeLibsTask::class.java) {
                        group = "verification"
                        description = "Verify release native libraries, their ABIs and 16 KB page alignment."
                        libraries.from(merged)
                        allowlist.set(
                            project.rootProject.layout.projectDirectory
                                .file("config/native-allow.txt"),
                        )
                    }
                project.tasks
                    .matching {
                        name in setOf("package$suffix", "package${suffix}Bundle", "assemble$suffix", "bundle$suffix")
                    }.configureEach { dependsOn(check) }
            }
        }
    }
}

@DisableCachingByDefault(because = "Native code verification has no generated output")
abstract class CheckNativeLibsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val libraries: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val allowlist: RegularFileProperty

    @TaskAction
    fun verify() {
        val allowed = allowedLibraries(allowlist.get().asFile)
        val binaries = libraries.asFileTree.matching { include("**/*.so") }.files
        val problems = nativeInventoryProblems(binaries.map { "${it.parentFile.name}/${it.name}" }).toMutableSet()
        for (binary in binaries) {
            val abi = binary.parentFile.name
            val path = "$abi/${binary.name}"
            if (binary.name !in allowed) problems.add("$path missing from config/native-allow.txt")
            try {
                checkNativeElf(binary, abi)
            } catch (invalid: IllegalArgumentException) {
                problems.add("$path: ${invalid.message}")
            }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
        logger.lifecycle("${binaries.size} native libraries verified")
    }
}

private const val COPIES_PER_ABI = 1
private const val LIBRARY_GROUP = 1
private const val FIRST_LINE = 1

internal fun nativeInventoryProblems(paths: List<String>): Set<String> {
    val expected = releaseNativePaths()
    val counts = paths.groupingBy { it }.eachCount()
    val problems = sortedSetOf<String>()
    for (path in expected - counts.keys) problems.add("Missing release library $path")
    for ((path, count) in counts) {
        if (path !in expected) problems.add("Unexpected release library $path")
        if (count > COPIES_PER_ABI) problems.add("Duplicate release library $path")
    }
    return problems
}

private fun allowedLibraries(file: File): Set<String> {
    val entries = mutableSetOf<String>()
    val entry = Regex("""([\w.+-]+\.so)\s+[\w.-]+:[\w.-]+""")
    file.readLines().forEachIndexed { index, raw ->
        val line = raw.substringBefore('#').trim()
        if (line.isEmpty()) return@forEachIndexed
        val name = entry.matchEntire(line)?.groupValues?.get(LIBRARY_GROUP)
        require(name != null && entries.add(name)) {
            "native-allow.txt:${index + FIRST_LINE}: expected a unique library.so and group:artifact"
        }
    }
    return entries
}

private const val PAGE_BYTES = 16_384L
private const val PT_LOAD = 1
private const val ELF32_ARM = 40
private const val ELF64_AARCH64 = 183

private const val ELF_MAGIC = 0x464c457f
private const val START = 0
private const val CLASS = 4
private const val CLASS_32: Byte = 1
private const val CLASS_64: Byte = 2
private const val ENCODING = 5
private const val LITTLE_ENDIAN: Byte = 1
private const val MACHINE = 18
private const val HEADER_32 = 52
private const val HEADER_64 = 64
private const val PHOFF_32 = 28
private const val PHOFF_64 = 32
private const val PHENTSIZE_32 = 42
private const val PHENTSIZE_64 = 54
private const val PHNUM_32 = 44
private const val PHNUM_64 = 56
private const val PROGRAM_HEADER_32 = 32
private const val PROGRAM_HEADER_64 = 56
private const val OFFSET_32 = 4
private const val OFFSET_64 = 8
private const val VADDR_32 = 8
private const val VADDR_64 = 16
private const val FILE_SIZE_32 = 16
private const val FILE_SIZE_64 = 32
private const val MEMORY_SIZE_32 = 20
private const val MEMORY_SIZE_64 = 40
private const val ALIGN_32 = 28
private const val ALIGN_64 = 48
private const val SINGLE_BIT = 1
private const val NO_BYTES = 0L
private const val ALIGNED = 0L
private const val UNSIGNED_SHORT = 0xffff
private const val UNSIGNED_INT = 0xffffffffL

// A merged library or a bundle extraction only needs small random-access reads.
internal fun checkNativeElf(
    file: File,
    abi: String,
) {
    RandomAccessFile(file, "r").use { input ->
        checkNativeElf(abi, input.length(), input::readHeader)
    }
}

// APK inspection already has the entry bytes. Slice only the validated header ranges.
internal fun checkNativeElf(
    bytes: ByteArray,
    abi: String,
) {
    val binary = ByteBuffer.wrap(bytes)
    checkNativeElf(abi, bytes.size.toLong()) { offset, size ->
        binary.slice(offset.toInt(), size).order(ByteOrder.LITTLE_ENDIAN)
    }
}

private fun checkNativeElf(
    abi: String,
    length: Long,
    readHeader: (Long, Int) -> ByteBuffer,
) {
    val wide = isWideAbi(abi)
    val headerSize = if (wide) HEADER_64 else HEADER_32
    require(length >= headerSize) { "truncated ELF header" }
    val header = readHeader(START.toLong(), headerSize)
    checkMachine(header, wide)
    val offset = if (wide) header.getLong(PHOFF_64) else header.unsignedInt(PHOFF_32)
    val size = header.unsignedShort(if (wide) PHENTSIZE_64 else PHENTSIZE_32)
    val count = header.unsignedShort(if (wide) PHNUM_64 else PHNUM_32)
    val expectedSize = if (wide) PROGRAM_HEADER_64 else PROGRAM_HEADER_32
    require(size == expectedSize && offset >= headerSize && count.toLong() * size <= length - offset) {
        "invalid ELF program header table"
    }
    var hasLoad = false
    repeat(count) { index ->
        val entry = readHeader(offset + index.toLong() * size, size)
        if (entry.getInt(START) == PT_LOAD) {
            checkLoad(entry, wide, length)
            hasLoad = true
        }
    }
    require(hasLoad) { "no LOAD segments" }
}

private fun isWideAbi(abi: String): Boolean =
    when (abi) {
        "arm64-v8a" -> true
        "armeabi-v7a" -> false
        else -> throw IllegalArgumentException("ABI $abi is not allowed")
    }

private fun checkMachine(
    header: ByteBuffer,
    wide: Boolean,
) {
    require(header.getInt(START) == ELF_MAGIC && header.get(ENCODING) == LITTLE_ENDIAN) { "expected little-endian ELF" }
    require(header.get(CLASS) == (if (wide) CLASS_64 else CLASS_32)) { "ELF class does not match ABI" }
    val expectedMachine = if (wide) ELF64_AARCH64 else ELF32_ARM
    require(header.unsignedShort(MACHINE) == expectedMachine) { "ELF machine does not match ABI" }
}

private fun checkLoad(
    entry: ByteBuffer,
    wide: Boolean,
    length: Long,
) {
    val align = if (wide) entry.getLong(ALIGN_64) else entry.unsignedInt(ALIGN_32)
    val offset = if (wide) entry.getLong(OFFSET_64) else entry.unsignedInt(OFFSET_32)
    val address = if (wide) entry.getLong(VADDR_64) else entry.unsignedInt(VADDR_32)
    val fileSize = if (wide) entry.getLong(FILE_SIZE_64) else entry.unsignedInt(FILE_SIZE_32)
    require(fileSize == NO_BYTES || (fileSize > NO_BYTES && offset in NO_BYTES..(length - fileSize))) {
        "invalid ELF LOAD file range"
    }
    val memorySize = if (wide) entry.getLong(MEMORY_SIZE_64) else entry.unsignedInt(MEMORY_SIZE_32)
    require(fileSize <= memorySize) { "ELF LOAD file size exceeds memory size" }
    val maxAddress = if (wide) ULong.MAX_VALUE else UNSIGNED_INT.toULong()
    require(memorySize == NO_BYTES || memorySize.dec().toULong() <= maxAddress - address.toULong()) {
        "ELF LOAD memory range exceeds ABI address space"
    }
    require(align >= PAGE_BYTES && align.countOneBits() == SINGLE_BIT) {
        "LOAD alignment $align must be a power of two of at least $PAGE_BYTES bytes"
    }
    require((address - offset) % align == ALIGNED) {
        "LOAD virtual address and offset disagree modulo $align"
    }
}

private fun RandomAccessFile.readHeader(
    offset: Long,
    size: Int,
): ByteBuffer {
    val bytes = ByteArray(size)
    seek(offset)
    readFully(bytes)
    return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
}

private fun ByteBuffer.unsignedShort(offset: Int): Int = getShort(offset).toInt() and UNSIGNED_SHORT

private fun ByteBuffer.unsignedInt(offset: Int): Long = getInt(offset).toLong() and UNSIGNED_INT
