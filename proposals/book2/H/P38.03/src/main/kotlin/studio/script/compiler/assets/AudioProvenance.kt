package studio.script.compiler.assets

/** The manifest supplies the use and measurements independently of intake metadata. */
internal object AudioProvenance {
    enum class Use { VOICE, BED, TENSION, CUE }
    data class Asset(val id: String, val use: Use, val bytes: Long, val sha256: String)
    enum class Issue {
        AUDIO_SIDECAR_MISSING, AUDIO_SIDECAR_INVALID, AUDIO_CONSENT_MISSING,
        AUDIO_IMITATION_REFUSED, AUDIO_LICENCE_MISSING, ASSET_CHECKSUM_MISMATCH,
    }

    private val digest = Regex("[0-9a-f]{64}")
    private val reference = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    private val fields = setOf(
        "source", "performer", "input_sha256", "output_sha256", "seconds", "lufs", "peak",
        "consent", "tool", "model", "imitates", "licence",
    )

    fun forbiddenKey(keys: Sequence<String>) = keys.any { it in fields }

    fun check(asset: Asset, data: Map<String, String>?): Issue? {
        if (data == null) return Issue.AUDIO_SIDECAR_MISSING
        val source = data["source"]
        if (source !in setOf("recorded", "synthetic", "library", "generated") ||
            !fields.containsAll(data.keys) || data["performer"].isNullOrBlank() ||
            !digest.matches(data["input_sha256"].orEmpty()) || !digest.matches(data["output_sha256"].orEmpty()) ||
            asset.bytes <= 0 || !reference.matches(asset.id) || asset.id in fields ||
            listOf("seconds", "lufs", "peak").any { data[it]?.toDoubleOrNull()?.isFinite() != true } ||
            data.getValue("seconds").toDouble() <= 0
        ) return Issue.AUDIO_SIDECAR_INVALID
        if (data["output_sha256"] != asset.sha256) return Issue.ASSET_CHECKSUM_MISMATCH
        if (source == "library" && data["licence"].isNullOrBlank()) return Issue.AUDIO_LICENCE_MISSING
        if (asset.use == Use.VOICE) {
            if (source == "recorded" && !reference.matches(data["consent"].orEmpty())) {
                return Issue.AUDIO_CONSENT_MISSING
            }
            if (source == "synthetic") {
                if (data["imitates"] != "nobody") return Issue.AUDIO_IMITATION_REFUSED
                if (data["tool"].isNullOrBlank() || data["model"].isNullOrBlank()) return Issue.AUDIO_SIDECAR_INVALID
            }
        }
        return null
    }
}
