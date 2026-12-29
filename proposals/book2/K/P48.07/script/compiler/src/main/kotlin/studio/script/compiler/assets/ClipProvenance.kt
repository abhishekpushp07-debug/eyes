package studio.script.compiler.assets

internal enum class ClipSource { FILMED, LIBRARY, GENERATED }

// Compiler input only. Results contain neither sidecar fields nor free-form diagnostic values.
internal data class ClipProvenance(
    val source: ClipSource,
    val maker: String,
    val licence: String,
    val headerSha256: Map<Int, String>,
    val recognisable: Boolean,
    val consentRef: String? = null,
    val tool: String? = null,
    val model: String? = null,
    val nobodyReal: Boolean? = null,
) {
    fun failure(observed: Map<Int, String>): String? = when {
        maker.isBlank() || licence.isBlank() -> "ASSET_PROVENANCE_INVALID"
        recognisable && consentRef.isNullOrBlank() -> "CLIP_CONSENT_MISSING"
        source == ClipSource.GENERATED && (recognisable || nobodyReal != true ||
            tool.isNullOrBlank() || model.isNullOrBlank() || consentRef != null) -> "CLIP_GENERATED_INVALID"
        observed != headerSha256 -> "ASSET_CHECKSUM_MISMATCH"
        else -> null
    }
}
