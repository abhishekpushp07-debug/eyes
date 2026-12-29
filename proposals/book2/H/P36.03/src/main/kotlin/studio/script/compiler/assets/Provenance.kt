package studio.script.compiler.assets

/** Build-only. Supply parsed intake fields and the hash measured by the manifest. */
internal object Provenance {
    private val kinds = setOf("photographed", "illustrated", "generated", "stock", "composed")
    private val checksum = Regex("[0-9a-fA-F]{64}")
    private val required = setOf("source", "maker", "licence", "date", "input_sha256", "output_sha256")
    private val keys = required + setOf("tool", "model")

    enum class Issue {
        ASSET_PROVENANCE_MISSING,
        ASSET_PROVENANCE_INVALID,
        ASSET_CHECKSUM_MISMATCH,
    }

    data class Finding(val issue: Issue, val fatal: Boolean)

    fun check(measuredSha256: String, sidecar: Map<String, String>?, release: Boolean): Finding? {
        if (sidecar == null) return Finding(Issue.ASSET_PROVENANCE_MISSING, release)
        if (!sidecar.keys.containsAll(required) || !keys.containsAll(sidecar.keys) ||
            sidecar.values.any { it.isBlank() } || sidecar["source"] !in kinds ||
            (sidecar["source"] == "generated" && ("tool" !in sidecar || "model" !in sidecar)) ||
            !checksum.matches(sidecar.getValue("input_sha256")) ||
            !checksum.matches(sidecar.getValue("output_sha256"))
        ) return Finding(Issue.ASSET_PROVENANCE_INVALID, true)
        if (!measuredSha256.equals(sidecar.getValue("output_sha256"), ignoreCase = true)) {
            return Finding(Issue.ASSET_CHECKSUM_MISMATCH, true)
        }
        return null
    }

    // Inspect decoded object keys directly. Ordinary text filters miss short names.
    fun forbiddenKey(decodedKeys: Sequence<String>): Boolean = decodedKeys.any { it in keys }
}
