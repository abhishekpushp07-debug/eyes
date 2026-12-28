package studio.build

import Device
import checkNativeElf
import deviceSpec
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import stripTitles
import java.io.File
import java.io.InputStream
import java.util.HexFormat
import java.util.zip.ZipFile

private const val ZERO_BYTES = 0L
private const val ABI_INDEX = 2

internal enum class ReleaseAbi(
    val id: String,
) {
    ARM64("arm64-v8a"),
    ARM32("armeabi-v7a"),
}

private val filamentLibraries = setOf("libfilament-jni.so", "libfilament-utils-jni.so", "libgltfio-jni.so")
private const val PATH_LIBRARY = "libandroidx.graphics.path.so"

/** Require the same ARM libraries before stripping and in the packaged base module. */
internal fun releaseNativePaths(): Set<String> {
    val names = filamentLibraries + PATH_LIBRARY
    return ReleaseAbi.entries.flatMap { abi -> names.map { "${abi.id}/$it" } }.toSet()
}

internal fun prepareNativeBaseline(
    bundle: File,
    output: File,
    binary: File,
) {
    stripTitles(bundle, output)
    ZipFile(output).use { it.verifyPackagedLibraries(it.requirePre3d(), binary) }
}

private fun ZipFile.requirePre3d(): Set<String> {
    val expected = ReleaseAbi.entries.mapTo(mutableSetOf()) { "base/lib/${it.id}/$PATH_LIBRARY" }
    val missing = expected.toMutableSet()
    for (entry in entries()) {
        if (entry.name.endsWith(".so")) {
            require(missing.remove(entry.name)) { "Unexpected pre-3D library: ${entry.name}" }
        }
    }
    require(missing.isEmpty()) { "Missing pre-3D libraries: $missing" }
    return expected
}

// Check the packaged bytes after stripping, in both bundles used for the comparison.
private fun ZipFile.verifyPackagedLibraries(
    paths: Set<String>,
    binary: File,
) {
    for (path in paths) {
        getInputStream(getEntry(path)).use { stream -> binary.outputStream().use(stream::copyTo) }
        try {
            checkNativeElf(binary, path.split('/')[ABI_INDEX])
        } catch (problem: IllegalArgumentException) {
            error("$path: ${problem.message}")
        }
    }
}

/** Both measurements must use the same bundletool device configuration and title inputs. */
internal data class MeasuredDownload(
    val beforeBytes: Long,
    val afterBytes: Long,
) {
    init {
        require(beforeBytes > ZERO_BYTES && afterBytes > ZERO_BYTES)
    }

    val delta: Long get() = afterBytes - beforeBytes
}

private fun InputStream.sha256Hex(): String = HexFormat.of().formatHex(use(::sha256))

internal fun File.bundleHash(): String = inputStream().sha256Hex()

private val packPath = Regex("""base/assets/titles/[a-z][a-z0-9_-]*/[^\\]*[^/\\]\.pack""")

private fun ZipFile.selectedPacks(): Map<String, String> {
    val packs = mutableMapOf<String, String>()
    for (entry in entries()) {
        val name = entry.name
        if (!name.endsWith(".pack")) continue
        require(packPath.matches(name) && name.split('/').none { it.isEmpty() || it == "." || it == ".." }) {
            "Unexpected pack path"
        }
        require(packs.put(name, getInputStream(entry).sha256Hex()) == null) { "Duplicate pack path" }
    }
    require(packs.isNotEmpty()) { "Missing release packs" }
    return packs
}

private fun File.checkBaselineFor(bundle: File) {
    val before =
        ZipFile(this).use {
            it.requirePre3d()
            it.selectedPacks()
        }
    require(before == ZipFile(bundle).use { it.selectedPacks() }) { "Different baseline pack selection or contents" }
}

internal class NativeReport private constructor(
    val baselineHash: String?,
    val bundleHash: String,
    val downloads: Map<ReleaseAbi, MeasuredDownload>,
    val libraries: Map<String, Long>,
    val rigs: Map<String, Long>,
) {
    val arm64 = downloads.getValue(ReleaseAbi.ARM64)
    val stackHeadroom: Long get() = STACK_BUDGET - arm64.delta
    val baseHeadroom: Long get() = BASE_BUDGET - arm64.afterBytes

    fun requireReleaseInventory() {
        val required = releaseNativePaths().mapTo(mutableSetOf()) { "base/lib/$it" }
        require(libraries.keys == required) { "Unexpected packaged native inventory" }
    }

    fun checkBudgets() {
        check(stackHeadroom >= ZERO_BYTES) { "3D arm64 download exceeds budget by ${-stackHeadroom} bytes" }
        check(baseHeadroom >= ZERO_BYTES) { "Base arm64 download exceeds budget by ${-baseHeadroom} bytes" }
    }

    fun identities(
        bundle: File,
        report: File,
    ): Map<String, String> {
        val nativeHash = render().byteInputStream().sha256Hex()
        check(bundle.bundleHash() == bundleHash && report.inputStream().sha256Hex() == nativeHash) {
            "Release bundle or native report changed during size measurement"
        }
        return mapOf("bundleSha256" to bundleHash, "nativeSha256" to nativeHash)
    }

    fun render(): String =
        buildString {
            appendLine("bundle sha256=$bundleHash")
            appendLine(baselineHash?.let { "baseline measured sha256=$it" } ?: "baseline historical phase=23")
            for (abi in ReleaseAbi.entries) {
                appendLine("device ${deviceSpec(abi.id)}")
                val item = downloads.getValue(abi)
                appendLine(
                    "${abi.id} download bytes before=${item.beforeBytes} after=${item.afterBytes} delta=${item.delta}",
                )
            }
            for ((entry, bytes) in libraries) appendLine("native $entry compressed=$bytes")
            for ((entry, bytes) in rigs) appendLine("rig $entry compressed=$bytes")
            appendLine("Rig entries compressed bytes ${rigs.values.sum()}")
            appendLine("arm64 remaining bytes base=$baseHeadroom stack=$stackHeadroom")
            val arm32 = downloads.getValue(ReleaseAbi.ARM32)
            appendLine(
                "arm32 comparison bytes base=${BASE_BUDGET - arm32.afterBytes} stack=${STACK_BUDGET - arm32.delta}",
            )
            val checksum = toString().byteInputStream().sha256Hex()
            appendLine("measurements sha256=$checksum")
        }

    companion object {
        private const val STACK_BUDGET = 6_500_000L
        private const val BASE_BUDGET = 15_000_000L
        private val native = Regex("""([^/]+)/lib/([^/]+)/([^/]+\.so)""")
        private val rig = Regex("""[^/]+/assets/rigs/.+""")

        /** Archive compression is diagnostic only. Download budgets use the measured split APK sizes. */
        fun read(
            bundle: File,
            measured: Map<ReleaseAbi, MeasuredDownload>,
            baseline: File? = null,
        ): NativeReport {
            require(measured.keys.containsAll(ReleaseAbi.entries)) { "Missing measured ABI" }
            val libraries = sortedMapOf<String, Long>()
            val rigs = sortedMapOf<String, Long>()
            val inventory = ReleaseAbi.entries.associate { it.id to mutableSetOf<Pair<String, String>>() }
            ZipFile(bundle).use { archive ->
                for (entry in archive.entries()) {
                    if (entry.isDirectory) continue
                    val name = entry.name
                    if (name.endsWith(".so")) {
                        val match = requireNotNull(native.matchEntire(name)) { "Unexpected native release path" }
                        val (module, abi, library) = match.destructured
                        val files = requireNotNull(inventory[abi]) { "Unexpected release ABI" }
                        require(files.add(module to library)) { "Duplicate native release path" }
                        require(entry.compressedSize >= ZERO_BYTES && libraries.put(name, entry.compressedSize) == null)
                    } else if (rig.matches(name)) {
                        require(entry.compressedSize >= ZERO_BYTES && rigs.put(name, entry.compressedSize) == null)
                    }
                }
            }
            val expected = inventory.getValue(ReleaseAbi.ARM64.id)
            require(expected.isNotEmpty()) { "Missing arm64 native libraries" }
            for ((abi, files) in inventory) {
                require(files == expected) { "Native inventory mismatch in $abi" }
            }
            baseline?.checkBaselineFor(bundle)
            return NativeReport(baseline?.bundleHash(), bundle.bundleHash(), measured.toMap(), libraries, rigs)
        }
    }
}

private val downloadRow = Regex("""download bytes before=(\d+) after=(\d+) delta=-?\d+""")

internal fun verifiedNativeReport(
    bundle: File,
    report: String,
    baseline: File? = null,
): NativeReport {
    val measured =
        ReleaseAbi.entries.associateWith { abi ->
            val prefix = "${abi.id} "
            val line =
                requireNotNull(report.lineSequence().singleOrNull { it.startsWith(prefix) }) {
                    "Missing or duplicate measurement for ${abi.id}"
                }
            val (before, after) = requireNotNull(downloadRow.matchEntire(line.removePrefix(prefix))).destructured
            MeasuredDownload(before.toLong(), after.toLong())
        }
    val native = NativeReport.read(bundle, measured, baseline)
    native.requireReleaseInventory()
    // Rebuild all rows, including deltas, headroom and the digest of the selected bundle.
    require(native.render() == report) { "Native report does not match the release bundle or measurements" }
    return native
}

@DisableCachingByDefault(because = "Bundletool uses the host AAPT2 executable")
abstract class NativeReportTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bundle: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val aapt2: RegularFileProperty

    @get:Optional
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val previous: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun measure() {
        val input = bundle.get().asFile
        val originalHash = input.bundleHash()
        val base = temporaryDir.resolve("base.aab")
        stripTitles(input, base)
        val baseline = previous.orNull?.asFile
        val beforeHash = baseline?.bundleHash()
        val binary = temporaryDir.resolve("packaged.so")
        val initial =
            baseline?.let { old ->
                temporaryDir.resolve("before.aab").also { prepareNativeBaseline(old, it, binary) }
            }
        val measurements =
            ReleaseAbi.entries.associateWith { abi ->
                val device = Device(abi.id, temporaryDir, aapt2.get().asFile)
                val start = initial?.let { device.download(device.build(it, "before")) } ?: before.getValue(abi)
                MeasuredDownload(start, device.download(device.build(base, "native")))
            }
        val result = NativeReport.read(input, measurements, baseline)
        result.requireReleaseInventory()
        ZipFile(input).use { it.verifyPackagedLibraries(result.libraries.keys, binary) }
        check(result.bundleHash == originalHash && input.bundleHash() == originalHash) {
            "Release bundle changed during native measurement"
        }
        check(result.baselineHash == beforeHash && baseline?.bundleHash() == beforeHash) {
            "Baseline changed during native measurement"
        }
        val summary = result.render()
        report.get().asFile.apply {
            parentFile.mkdirs()
            writeText(summary)
        }
        logger.lifecycle(summary)
        logger.lifecycle("${result.libraries.size} packaged libraries verified for 16 KB pages")
        result.checkBudgets()
    }

    private companion object {
        // Pre-3D :app:sizeReport base downloads. See docs/size.md for the precise build and device specs.
        const val PRE_3D_ARM64_BYTES = 1_979_526L
        const val PRE_3D_ARM32_BYTES = 1_979_274L
        val before = mapOf(ReleaseAbi.ARM64 to PRE_3D_ARM64_BYTES, ReleaseAbi.ARM32 to PRE_3D_ARM32_BYTES)
    }
}
