package studio.build

import java.io.File
import java.util.zip.ZipFile

internal enum class ReleaseAbi(
    val id: String,
) {
    ARM64("arm64-v8a"),
    ARM32("armeabi-v7a"),
}

/** Both measurements must use the same bundletool device configuration and title inputs. */
internal data class MeasuredDownload(
    val beforeBytes: Long,
    val afterBytes: Long,
) {
    init {
        require(beforeBytes > 0 && afterBytes > 0)
    }

    val delta: Long get() = afterBytes - beforeBytes
}

internal class NativeReport private constructor(
    val downloads: Map<ReleaseAbi, MeasuredDownload>,
    val libraries: Map<String, Long>,
    val rigs: Map<String, Long>,
) {
    private val arm64 = downloads.getValue(ReleaseAbi.ARM64)
    val stackHeadroom: Long get() = STACK_BUDGET - arm64.delta
    val baseHeadroom: Long get() = BASE_BUDGET - arm64.afterBytes

    fun checkBudgets() {
        check(stackHeadroom >= 0) { "3D arm64 download exceeds budget by ${-stackHeadroom} bytes" }
        check(baseHeadroom >= 0) { "Base arm64 download exceeds budget by ${-baseHeadroom} bytes" }
    }

    fun render(): String =
        buildString {
            for (abi in ReleaseAbi.entries) {
                val item = downloads.getValue(abi)
                appendLine(
                    "${abi.id} download bytes before=${item.beforeBytes} after=${item.afterBytes} delta=${item.delta}",
                )
            }
            for ((entry, bytes) in libraries) appendLine("native $entry compressed=$bytes")
            for ((entry, bytes) in rigs) appendLine("rig $entry compressed=$bytes")
            appendLine("Rig entries compressed bytes ${rigs.values.sum()}")
            appendLine("arm64 remaining bytes base=$baseHeadroom stack=$stackHeadroom")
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
        ): NativeReport {
            require(measured.keys.containsAll(ReleaseAbi.entries)) { "Missing measured ABI" }
            val libraries = sortedMapOf<String, Long>()
            val rigs = sortedMapOf<String, Long>()
            val inventory = ReleaseAbi.entries.associate { it.id to mutableSetOf<Pair<String, String>>() }
            ZipFile(bundle).use { archive ->
                for (entry in archive.entries()) {
                    if (entry.isDirectory) continue
                    val name = entry.name
                    val match = native.matchEntire(name)
                    if (match != null) {
                        val (module, abi, library) = match.destructured
                        val files = requireNotNull(inventory[abi]) { "Unexpected release ABI $abi" }
                        require(files.add(module to library)) { "Duplicate native release path" }
                        require(entry.compressedSize >= 0 && libraries.put(name, entry.compressedSize) == null)
                    } else if (rig.matches(name)) {
                        require(entry.compressedSize >= 0 && rigs.put(name, entry.compressedSize) == null)
                    }
                }
            }
            val expected = inventory.getValue(ReleaseAbi.ARM64.id)
            require(expected.isNotEmpty()) { "Missing arm64 native libraries" }
            for ((abi, files) in inventory) {
                require(files == expected) {
                    "Native inventory mismatch in $abi, missing=${expected - files} extra=${files - expected}"
                }
            }
            return NativeReport(measured.toMap(), libraries, rigs)
        }
    }
}
