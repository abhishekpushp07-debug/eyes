package studio.build

import java.io.File
import java.util.zip.ZipFile

internal enum class ReleasePart { CODE, RESOURCES, NATIVE, STUDIO_ASSETS, TITLE_PACKS }

internal data class CompressedFile(
    val path: String,
    val kind: ReleasePart,
    val bytes: Long,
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
            ).take(10)

    val parts: Map<ReleasePart, Long> =
        ReleasePart.entries.associateWith { part ->
            files.filter { it.kind == part }.sumOf { it.bytes }
        }

    fun failures(): List<String> =
        buildList {
            if (arm64.afterBytes > BASE) add("Base exceeds budget by ${arm64.afterBytes - BASE} bytes")
            if (arm64.delta > STACK) add("3D exceeds budget by ${arm64.delta - STACK} bytes")
            for (file in files) {
                if (file.kind == ReleasePart.TITLE_PACKS && file.bytes > SCRIPT) {
                    add("${file.path} exceeds script budget by ${file.bytes - SCRIPT} bytes")
                }
            }
        }

    fun report(): String =
        buildString {
            appendLine("arm64 download bytes ${arm64.afterBytes}")
            appendLine("3D added bytes ${arm64.delta}")
            for ((part, size) in parts) appendLine("$part compressed bytes $size")
            for (item in largest) appendLine("${item.bytes} ${item.path}")
        }

    companion object {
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
                    require(entry.compressedSize >= 0)
                    files += CompressedFile(path, kind, entry.compressedSize)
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
            return parts.size >= 3 && parts[1] == "assets" &&
                parts.none { it.isBlank() || it == "." || it == ".." || '\\' in it }
        }

        private fun classify(
            path: String,
            packs: Set<String>,
        ): ReleasePart? {
            val abi = native.matchEntire(path)?.groupValues?.get(1)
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
