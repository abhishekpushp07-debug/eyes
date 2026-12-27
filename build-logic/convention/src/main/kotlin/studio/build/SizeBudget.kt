package studio.build

import com.android.tools.profgen.ArtProfile
import groovy.json.JsonOutput
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

internal enum class ReleasePart { CODE, RESOURCES, NATIVE, STUDIO_ASSETS, TITLE_PACKS }

internal data class CompressedFile(
    val path: String,
    val kind: ReleasePart,
    val bytes: Long,
    val payloadBytes: Long,
)

/**
 * Archive-entry sizes explain the release download. Bundletool measurements include
 * split selection, compression and package overhead and are authoritative for the base.
 */
internal class SizeBudget private constructor(
    private val files: List<CompressedFile>,
    private val arm64: MeasuredDownload,
) {
    val largest: List<CompressedFile> =
        files
            .sortedWith(
                compareByDescending<CompressedFile> { it.bytes }.thenBy { it.path },
            ).take(LARGEST_FILES)

    val parts: Map<ReleasePart, Long> =
        ReleasePart.entries.associateWith { part ->
            files.filter { it.kind == part }.sumOf { it.bytes }
        }

    val episodes = files.filter { it.kind == ReleasePart.TITLE_PACKS && !it.path.endsWith("/title.pack") }

    fun failures(): List<String> =
        buildList {
            if (arm64.afterBytes > BASE) add("Base exceeds budget by ${arm64.afterBytes - BASE} bytes")
            if (arm64.delta > STACK) add("3D exceeds budget by ${arm64.delta - STACK} bytes")
            for (file in episodes) {
                if (file.payloadBytes > SCRIPT) {
                    add("${file.path} exceeds script budget by ${file.payloadBytes - SCRIPT} bytes")
                }
            }
        }

    fun report(): String =
        buildString {
            appendLine("arm64 base download bytes ${arm64.afterBytes}")
            appendLine("3D added bytes ${arm64.delta}")
            for ((part, size) in parts) appendLine("$part compressed bytes $size")
            for (item in largest) appendLine("${item.bytes} ${item.path}")
        }

    companion object {
        private const val LARGEST_FILES = 10
        private const val ASSET_COMPONENTS = 3
        private const val ASSET_DIRECTORY = 1
        private const val BASE = 15_000_000L
        private const val STACK = 6_500_000L
        private const val SCRIPT = 60_000L
        private val native = Regex("""[^/]+/lib/([^/]+)/[^/]+\.so""")

        /**
         * The shipping manifest supplies the complete script-only pack inventory.
         * Use the pack format's independent archive path recognizer to catch omissions
         * as well as missing files. Media must never be charged as script payload.
         */
        fun inspect(
            bundle: File,
            arm64: MeasuredDownload,
            scriptPacks: Set<String>,
            isScriptPack: (String) -> Boolean,
        ): SizeBudget {
            val expected = scriptPacks.toSet()
            require(expected.isNotEmpty()) { "Missing release pack manifest" }
            require(expected.all(::isAssetPath)) { "Expected a module-relative asset path for each pack" }
            val files = mutableListOf<CompressedFile>()
            val paths = mutableSetOf<String>()
            ZipFile(bundle).use { archive ->
                for (entry in archive.entries()) {
                    if (entry.isDirectory) continue
                    val path = entry.name
                    require(paths.add(path)) { "Duplicate release entry" }
                    val kind = classify(path, expected) ?: continue
                    require(entry.compressedSize >= EMPTY_BYTES && entry.size >= EMPTY_BYTES)
                    files += CompressedFile(path, kind, entry.compressedSize, entry.size)
                }
            }
            val found = paths.filterTo(mutableSetOf(), isScriptPack)
            require(found == expected) {
                "Script inventory mismatch, missing=${expected - found} extra=${found - expected}"
            }
            return SizeBudget(files, arm64)
        }

        private fun isAssetPath(path: String): Boolean {
            val parts = path.split('/')
            return parts.size >= ASSET_COMPONENTS && parts[ASSET_DIRECTORY] == "assets" &&
                parts.none { it.isBlank() || it == "." || it == ".." || '\\' in it }
        }

        private fun classify(
            path: String,
            packs: Set<String>,
        ): ReleasePart? {
            val abi = native.matchEntire(path)?.destructured?.component1()
            return when {
                path in packs -> ReleasePart.TITLE_PACKS
                abi == ReleaseAbi.ARM64.id -> ReleasePart.NATIVE
                abi != null -> null
                path.endsWith(".dex") -> ReleasePart.CODE
                "/assets/" in path -> ReleasePart.STUDIO_ASSETS
                "/res/" in path || path.endsWith("/resources.pb") -> ReleasePart.RESOURCES
                else -> null
            }
        }
    }
}

/** Verify every selected title asset, but charge only the packs against the script budget. */
internal fun inspectStaged(
    release: File,
    metrics: MeasuredDownload,
    directory: File,
): SizeBudget {
    val assets =
        directory
            .resolve("titles")
            .walkTopDown()
            .filter { it.isFile }
            .associateBy { "base/assets/" + it.relativeTo(directory).invariantSeparatorsPath }
    val packs = assets.keys.filterTo(mutableSetOf()) { it.endsWith(".pack") }
    val result = SizeBudget.inspect(release, metrics, packs) { it.endsWith(".pack") }
    ZipFile(release).use { archive ->
        val entries = archive.entries().asSequence().filterNot { it.isDirectory }
        val titles = entries.map { it.name }.filter { it.substringAfter('/').startsWith("assets/titles/") }
        require(titles.toSet() == assets.keys) { "Title asset inventory differs from release staging" }
        for ((name, file) in assets) {
            val entry = requireNotNull(archive.getEntry(name))
            require(
                entry.size == file.length() &&
                    archive.getInputStream(entry).use(::sha256).contentEquals(file.inputStream().use(::sha256)),
            ) { "Title asset differs from release staging: $name" }
        }
    }
    return result
}

private const val EMPTY_BYTES = 0L
private const val BUFFER_START = 0
private const val END_OF_STREAM = -1

internal fun sha256(input: InputStream): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val n = input.read(buffer)
        if (n == END_OF_STREAM) return digest.digest()
        digest.update(buffer, BUFFER_START, n)
    }
}

/** Use the measurements of this very bundle from nativeReport, including its packaged ELF checks. */
@DisableCachingByDefault(because = "The measurements and top ten should print on each invocation")
abstract class SizeBudgetTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bundle: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val nativeReport: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val profile: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val staged: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun measure() {
        val release = bundle.get().asFile
        val evidence = nativeReport.get().asFile
        val measured = verifiedNativeReport(release, evidence.readText())
        val metrics = measured.arm64
        val result = inspectStaged(release, metrics, staged.get().asFile)
        logger.lifecycle(result.report())
        val rules = profile.get().asFile.useLines { lines -> lines.count { it.isNotBlank() && !it.startsWith('#') } }
        val bytes = packagedProfile(release)
        val summary = measured.identities(release, evidence) + result.facts(metrics, rules, bytes)
        logger.lifecycle("Release size and profile {}", summary)
        report.get().asFile.apply {
            parentFile?.mkdirs()
            writeText(JsonOutput.toJson(summary) + "\n")
        }
        check(result.failures().isEmpty()) { result.failures().joinToString("\n") }
    }
}

private val downloadRow = Regex("""download bytes before=(\d+) after=(\d+) delta=-?\d+""")

internal fun verifiedNativeReport(
    bundle: File,
    report: String,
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
    val native = NativeReport.read(bundle, measured)
    native.requireReleaseInventory()
    // Rebuild all rows, including deltas, headroom and the digest of the selected bundle.
    require(native.render() == report) { "Native report does not match the release bundle or measurements" }
    return native
}

private val profileFiles =
    setOf("BUNDLE-METADATA/com.android.tools.build.profiles/baseline.prof", "base/assets/dexopt/baseline.prof")

internal fun packagedProfile(bundle: File): Long =
    ZipFile(bundle).use { archive ->
        val entries =
            archive
                .entries()
                .asSequence()
                .filter { it.name in profileFiles }
                .toList()
        require(entries.isNotEmpty()) { "Missing baseline profile" }
        require(entries.distinctBy { it.name }.size == entries.size) { "Duplicate baseline profile" }
        for (entry in entries) {
            require(entry.size > PROFILE_HEADER) { "Missing ART profile records" }
            archive.getInputStream(entry).buffered().use(::checkProfile)
        }
        entries.sumOf { it.size }
    }

private fun checkProfile(input: InputStream) {
    val header = "pro\u0000010\u0000".encodeToByteArray()
    input.mark(header.size + Byte.SIZE_BYTES)
    require(input.readNBytes(header.size).contentEquals(header)) { "Invalid profile header" }
    val dexCount = input.read()
    require(dexCount >= MIN_DEX_COUNT) { "Missing ART profile records" }
    input.reset()
    val profile = requireNotNull(ArtProfile(input)) { "Invalid baseline profile" }
    val records = profile.profileData.values
    require(records.size == dexCount) { "Incomplete ART profile" }
    require(records.any { it.typeIndexes.isNotEmpty() || it.classIndexes.isNotEmpty() || it.methods.isNotEmpty() }) {
        "Missing packaged baseline rules"
    }
}

private const val PROFILE_HEADER = 17L
private const val MIN_DEX_COUNT = 1
private const val MIN_PROFILE_RULES = 1

internal fun SizeBudget.facts(
    download: MeasuredDownload,
    rules: Int,
    bytes: Long,
): Map<String, Number> {
    require(episodes.isNotEmpty() && rules >= MIN_PROFILE_RULES && bytes > EMPTY_BYTES) {
        "Missing episode or baseline profile"
    }
    return mapOf(
        "baseBytes" to download.afterBytes,
        "stackBytes" to download.delta,
        "largestEpisodeBytes" to episodes.maxOf { it.payloadBytes },
        "episodeCount" to episodes.size,
        "baselineRules" to rules,
        "profileBytes" to bytes,
    ) + parts.mapKeys { (part, _) -> part.name.lowercase() + "Bytes" }
}
