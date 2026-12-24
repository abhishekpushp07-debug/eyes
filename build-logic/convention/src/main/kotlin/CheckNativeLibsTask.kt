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

internal fun nativeInventoryProblems(paths: List<String>): Set<String> {
    val expected = setOf("arm64-v8a/libandroidx.graphics.path.so", "armeabi-v7a/libandroidx.graphics.path.so")
    val counts = paths.groupingBy { it }.eachCount()
    val problems = sortedSetOf<String>()
    for (path in expected - counts.keys) problems.add("Missing release library $path")
    for ((path, count) in counts) {
        if (path !in expected) problems.add("Unexpected release library $path")
        if (count > 1) problems.add("Duplicate release library $path")
    }
    return problems
}

private fun allowedLibraries(file: File): Set<String> {
    val entries = mutableSetOf<String>()
    val entry = Regex("""([\w.+-]+\.so)\s+[\w.-]+:[\w.-]+""")
    file.readLines().forEachIndexed { index, raw ->
        val line = raw.substringBefore('#').trim()
        if (line.isEmpty()) return@forEachIndexed
        val name = entry.matchEntire(line)?.groupValues?.get(1)
        require(name != null && entries.add(name)) {
            "native-allow.txt:${index + 1}: expected a unique library.so and group:artifact"
        }
    }
    return entries
}

private const val PAGE_BYTES = 16_384L
private const val PT_LOAD = 1
private const val ELF32_ARM = 40
private const val ELF64_AARCH64 = 183

// Read only the ELF header and program headers, even for large shared libraries.
internal fun checkNativeElf(
    file: File,
    abi: String,
) {
    val wide =
        when (abi) {
            "arm64-v8a" -> true
            "armeabi-v7a" -> false
            else -> throw IllegalArgumentException("ABI $abi is not allowed")
        }
    RandomAccessFile(file, "r").use { input ->
        val headerSize = if (wide) 64 else 52
        require(input.length() >= headerSize) { "truncated ELF header" }
        val header = input.readHeader(0, headerSize)
        require(header.getInt(0) == 0x464c457f && header.get(5).toInt() == 1) { "expected little-endian ELF" }
        require(header.get(4).toInt() == (if (wide) 2 else 1)) { "ELF class does not match ABI" }
        val expectedMachine = if (wide) ELF64_AARCH64 else ELF32_ARM
        require(header.unsignedShort(18) == expectedMachine) { "ELF machine does not match ABI" }
        val offset = if (wide) header.getLong(32) else header.unsignedInt(28)
        val size = header.unsignedShort(if (wide) 54 else 42)
        val count = header.unsignedShort(if (wide) 56 else 44)
        val minimum = if (wide) 56 else 32
        require(size >= minimum && offset >= headerSize && count.toLong() * size <= input.length() - offset) {
            "invalid ELF program header table"
        }
        var loads = 0
        for (i in 0 until count) {
            val entry = input.readHeader(offset + i.toLong() * size, minimum)
            if (entry.getInt(0) == PT_LOAD) {
                checkAlignment(entry, wide)
                loads++
            }
        }
        require(loads > 0) { "no LOAD segments" }
    }
}

private fun checkAlignment(
    entry: ByteBuffer,
    wide: Boolean,
) {
    val align = if (wide) entry.getLong(48) else entry.unsignedInt(28)
    val offset = if (wide) entry.getLong(8) else entry.unsignedInt(4)
    val address = if (wide) entry.getLong(16) else entry.unsignedInt(8)
    require(align >= PAGE_BYTES && align.countOneBits() == 1) {
        "LOAD alignment $align must be a power of two of at least $PAGE_BYTES bytes"
    }
    require((address - offset) % PAGE_BYTES == 0L) { "LOAD virtual address and offset disagree modulo $PAGE_BYTES" }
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

private fun ByteBuffer.unsignedShort(offset: Int): Int = getShort(offset).toInt() and 0xffff

private fun ByteBuffer.unsignedInt(offset: Int): Long = getInt(offset).toLong() and 0xffffffffL
