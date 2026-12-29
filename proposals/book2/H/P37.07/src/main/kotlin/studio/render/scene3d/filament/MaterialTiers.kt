package studio.render.scene3d.filament

internal object MaterialTiers {
    enum class Tier { REFERENCE, MID, FLOOR }
    enum class Kind { GLASS, PAPER, THREAD }
    enum class Finish { REFRACTION, BLEND_HIGHLIGHT, TWO_SIDED_TEXTURES, ALPHA_TO_COVERAGE, MASK, STILLS }

    fun finish(tier: Tier, kind: Kind, liveAllowed: Boolean, samples: Int): Finish {
        if (!liveAllowed || tier == Tier.FLOOR || samples < 1) return Finish.STILLS
        val reference = tier == Tier.REFERENCE
        return when (kind) {
            Kind.GLASS -> if (reference) Finish.REFRACTION else Finish.BLEND_HIGHLIGHT
            Kind.PAPER -> Finish.TWO_SIDED_TEXTURES
            Kind.THREAD -> if (reference && samples > 1) Finish.ALPHA_TO_COVERAGE else Finish.MASK
        }
    }

    // Resolved image indices, not sampler or texture slots. Unresolved images are null.
    data class Sheet(val front: Int?, val back: Int?)
    data class Issue(val code: String, val extension: String? = null, val sheet: Int? = null)

    private val packing = setOf("KHR_texture_basisu", "KHR_mesh_quantization", "EXT_meshopt_compression")

    /** Check every state before tier selection. The pinned loader has no verified material extensions. */
    fun inspect(
        used: Set<String>,
        required: Set<String>,
        textureOverrides: Set<String>,
        sheets: List<Sheet>,
    ): List<Issue> = buildList {
        for (name in ((used + required + textureOverrides) - packing).sorted()) {
            add(Issue("ASSET_MODEL_EXTENSION", extension = name))
        }
        for ((index, sheet) in sheets.withIndex()) {
            if (sheet.front == null || sheet.front < 0) {
                add(Issue("ASSET_MODEL_FRONT_TEXTURE", sheet = index))
            }
            if (sheet.back == null || sheet.back < 0 || sheet.back == sheet.front) {
                add(Issue("ASSET_MODEL_BACK_TEXTURE", sheet = index))
            }
        }
    }
}
