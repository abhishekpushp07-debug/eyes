package studio.script.compiler.check

import java.text.Normalizer
import java.util.Locale

/**
 * Run once per title language, on visible uses with localized labels already resolved.
 * The language policy supplies both opening phrases and the word-boundary convention.
 */
internal class AltText(
    private val language: Locale,
    imageOf: String,
    pictureOf: String,
    private val requiresWordBoundary: Boolean = true,
) {
    private val openings = listOf(key(imageOf), key(pictureOf)).also { phrases ->
        require(phrases.none { it.isEmpty() })
    }

    enum class Kind { WALLPAPER, BACKDROP, AVATAR, CHAT_PHOTOGRAPH, OTHER }

    data class Region(val id: String, val label: String, val answeredOptionLabel: String)

    data class Image(
        val id: String,
        val kind: Kind,
        val description: String?,
        val alt: String? = null,
        val decorative: Boolean = false,
        val placeName: String? = null,
        val regions: List<Region> = emptyList(),
    )

    enum class Code {
        ASSET_ALT_MISSING,
        ASSET_ALT_NOT_DECORATIVE,
        ASSET_ALT_TOO_LONG,
        ASSET_ALT_PREFIX,
        BIND_REGION_LABEL_LEAKS,
    }

    data class Error(val code: Code, val imageId: String, val regionId: String? = null)
    data class BriefEntry(val imageId: String, val description: String?, val required: Boolean)
    data class Result(val errors: List<Error>, val writingBrief: List<BriefEntry>)

    fun check(images: Iterable<Image>, release: Boolean): Result {
        val errors = mutableListOf<Error>()
        val brief = mutableListOf<BriefEntry>()
        for (image in images) {
            val allowed = when (image.kind) {
                Kind.WALLPAPER, Kind.AVATAR -> true
                Kind.BACKDROP -> key(image.placeName.orEmpty()).isNotEmpty()
                else -> false
            }
            if (image.decorative && !allowed) {
                errors += Error(Code.ASSET_ALT_NOT_DECORATIVE, image.id)
            }

            val alt = image.alt.orEmpty()
            val text = key(alt)
            if (text.isEmpty()) {
                // Keep the writer's source description verbatim, never substitute it for alt.
                brief += BriefEntry(image.id, image.description, required = !(image.decorative && allowed))
                // A rejected decorative mark already has its own error.
                if (release && !image.decorative) errors += Error(Code.ASSET_ALT_MISSING, image.id)
            } else {
                if (alt.codePointCount(0, alt.length) > 240) errors += Error(Code.ASSET_ALT_TOO_LONG, image.id)
                if (openings.any { text.hasOpening(it) }) errors += Error(Code.ASSET_ALT_PREFIX, image.id)
            }

            for (region in image.regions) {
                val label = key(region.label)
                if (label.isNotEmpty() && label == key(region.answeredOptionLabel)) {
                    errors += Error(Code.BIND_REGION_LABEL_LEAKS, image.id, region.id)
                }
            }
        }
        return Result(errors, brief)
    }

    private fun String.hasOpening(phrase: String): Boolean =
        startsWith(phrase) && (!requiresWordBoundary || length == phrase.length ||
            !Character.isLetterOrDigit(codePointAt(phrase.length)))

    private fun key(value: String): String =
        Normalizer.normalize(value.replace(invisible, ""), Normalizer.Form.NFKC)
            .replace(spaces, " ")
            .trim()
            .lowercase(language)

    private companion object {
        // Drop controls, Hangul fillers and variation selectors before composing accented letters.
        val invisible = Regex(
            """[\p{Cf}\p{Cc}\u034f\u115f\u1160\u3164\uffa0\u180b-\u180d\u180f""" +
                """\ufe00-\ufe0f\x{E0100}-\x{E01EF}&&[^\s\u0085]]""",
        )
        val spaces = Regex("""[\p{Z}\s\u0085\u2800]+""")
    }
}
