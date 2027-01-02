package studio.script.compiler.check

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.text.Normalizer
import java.util.IllformedLocaleException
import java.util.Locale
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target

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
    data class CheckedUse(val episode: Int, val id: String, val ordinal: Int, val language: String, val result: Result)
    data class Use(val episode: Int, val id: String, val ordinal: Int)
    data class Question(val episode: Int, val pc: Int, val id: String, val ordinal: Int)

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
            if (alt.codePointCount(0, alt.length) > 240) errors += Error(Code.ASSET_ALT_TOO_LONG, image.id)
            val text = key(alt)
            if (text.isEmpty()) {
                // Keep the writer's source description verbatim, never substitute it for alt.
                brief += BriefEntry(image.id, image.description, required = !(image.decorative && allowed))
                // A rejected decorative mark already has its own error.
                if (release && !image.decorative) errors += Error(Code.ASSET_ALT_MISSING, image.id)
            } else if (openings.any { text.hasOpening(it) }) {
                errors += Error(Code.ASSET_ALT_PREFIX, image.id)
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

    /** A private build output per language, including an empty list after the last correction. */
    fun writeBrief(buildDir: Path, result: Result): Path {
        val tag = language.toLanguageTag()
        val directory = Files.createDirectories(buildDir.resolve("alt-briefs"))
        val target = directory.resolve("missing-$tag.html")
        val pending = Files.createTempFile(directory, "brief-", ".tmp")
        try {
            Files.newBufferedWriter(pending).use { out ->
                out.appendLine("""<!doctype html><meta charset="utf-8"><title>Missing alt · $tag</title>""")
                out.appendLine("<style>td{white-space:pre-wrap;overflow-wrap:anywhere}</style>")
                out.appendLine("<table><caption>Missing alt · $tag · ${result.writingBrief.size}</caption>")
                out.appendLine("<tr><th>Image</th><th>Alt</th><th>Script description</th></tr>")
                for (entry in result.writingBrief) {
                    val status = if (entry.required) "Required" else "Optional"
                    out.append("<tr><td>").append(entry.imageId.html()).append("</td>")
                    out.append("<td>").append(status).append("</td><td>")
                    out.append(entry.description.orEmpty().html()).appendLine("</td></tr>")
                }
                out.appendLine("</table>")
            }
            return Files.move(pending, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(pending)
        }
    }

    private fun String.html() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun String.hasOpening(phrase: String): Boolean =
        startsWith(phrase) && (!requiresWordBoundary || length == phrase.length ||
            !Character.isLetterOrDigit(codePointAt(phrase.length)))

    private fun key(value: String): String =
        Normalizer.normalize(value.replace(invisible, ""), Normalizer.Form.NFKC)
            .replace(spaces, " ")
            .trim()
            .lowercase(language)

    companion object {
        /** Link every top-level Ask's hotspot assets to occurrences before reading any translation. */
        fun requiredRegions(
            visibleIds: Map<Int, List<String>>,
            packs: Map<Int, EpisodePack>,
            questions: List<Question>,
        ): Map<Use, Set<String>>? {
            if (packs.keys != visibleIds.keys) return null
            val first = packs.values.firstOrNull()?.header ?: return null
            val links = questions.associateBy { Triple(it.episode, it.pc, it.id) }.toMutableMap()
            if (links.size != questions.size) return null
            val required = mutableMapOf<Use, Set<String>>()
            for ((episode, pack) in packs) {
                val header = pack.header
                if (header.episode != episode || header.title != first.title || header.season != first.season) return null
                val counts = visibleIds.getValue(episode).groupingBy { it }.eachCount()
                for ((pc, op) in pack.ops.withIndex()) {
                    if (op !is Op.Ask) continue
                    val ask = pack.interactions.getOrNull(op.interaction) ?: return null
                    val options = ask.options.flatMap { it.targets }
                    if (hasNestedHotspot(options)) return null
                    val hotspots = options.filterIsInstance<Target.Hotspot>()
                    for ((id, targets) in hotspots.groupBy { it.asset.value }) {
                        val link = links.remove(Triple(episode, pc, id)) ?: return null
                        if (link.ordinal !in 0 until (counts[id] ?: 0)) return null
                        val regions = targets.map { it.region }.toSet()
                        if (regions.size != targets.size || regions.any { it.isBlank() }) return null
                        if (required.put(Use(episode, id, link.ordinal), regions) != null) return null
                    }
                }
            }
            return required.takeIf { links.isEmpty() }
        }

        // A compound target has no approved occurrence link. Never drop its picture or flatten its meaning.
        private fun hasNestedHotspot(targets: List<Target>): Boolean {
            val nested = ArrayDeque<Target>()
            fun descend(target: Target) {
                when (target) {
                    is Target.Against -> nested.addLast(target.target)
                    is Target.Sequence -> nested.addAll(target.items)
                    else -> Unit
                }
            }
            targets.forEach(::descend)
            while (nested.isNotEmpty()) {
                val child = nested.removeLast()
                if (child is Target.Hotspot) return true
                descend(child)
            }
            return false
        }

        /** Null means incomplete evidence. Resolve missing words as an Image with null alt. */
        fun checkVisible(
            languages: Set<String>,
            visibleIds: Map<Int, List<String>>,
            policies: Map<String, AltText>,
            resolve: (episode: Int, id: String, ordinal: Int, language: String) -> Image?,
        ): List<CheckedUse>? = checkVisible(languages, visibleIds, policies, emptyMap(), resolve)

        fun checkVisible(
            languages: Set<String>,
            visibleIds: Map<Int, List<String>>,
            policies: Map<String, AltText>,
            required: Map<Use, Set<String>>,
            resolve: (episode: Int, id: String, ordinal: Int, language: String) -> Image?,
        ): List<CheckedUse>? {
            if (languages.isEmpty() || policies.keys != languages || visibleIds.isEmpty()) return null
            val rules = languages.associateWith { policies.getValue(it) }
            val locales = mutableSetOf<Locale>()
            for ((tag, policy) in rules) {
                val locale = try {
                    Locale.Builder().setLanguageTag(tag).build()
                } catch (_: IllformedLocaleException) {
                    return null
                }
                if (locale.language.isEmpty() || locale != policy.language || !locales.add(locale)) return null
            }
            val roster = visibleIds.mapValues { (_, ids) -> ids.toList() }
            val checks = mutableListOf<CheckedUse>()
            for ((episode, ids) in roster) {
                if (episode < 1) return null
                val counts = mutableMapOf<String, Int>()
                for (id in ids) {
                    if (id.isBlank()) return null
                    val ordinal = counts[id] ?: 0
                    counts[id] = ordinal + 1
                    val expected = required[Use(episode, id, ordinal)].orEmpty()
                    var binding: Triple<Kind, Boolean, Map<String, Int>>? = null
                    for ((tag, policy) in rules) {
                        val image = resolve(episode, id, ordinal, tag) ?: return null
                        if (image.id != id) return null
                        // Translations may reorder labels but must cover the same targets for this use.
                        val targets = image.regions.groupingBy { it.id }.eachCount()
                        if (expected.any { targets[it] != 1 }) return null
                        val current = Triple(image.kind, image.decorative, targets)
                        if (binding != null && binding != current) return null
                        binding = current
                        val result = policy.check(listOf(image), release = true)
                        checks += CheckedUse(episode, id, ordinal, tag, result)
                    }
                }
            }
            return checks
        }

        // Drop invisible marks before composition. Keep visible Khmer vowel signs from U+17B6.
        private val invisible = Regex(
            """[\p{Cf}\p{Cc}\u034f\u115f\u1160\u17b4\u17b5\u3164\uffa0\u180b-\u180d\u180f""" +
                """\ufe00-\ufe0f\x{E0100}-\x{E01EF}&&[^\s\u0085]]""",
        )
        private val spaces = Regex("""[\p{Z}\s\u0085\u2800]+""")
    }
}

/** Compiler-owned roster. Recheck localized bindings on each call without exporting private writing. */
public class VisibleArt private constructor(
    languages: Set<String>,
    visibleIds: Map<Int, List<String>>,
    policies: Map<String, AltText>,
    private val required: Map<AltText.Use, Set<String>>?,
    private val resolve: (Int, String, Int, String) -> AltText.Image?,
) {
    /** Compatibility for callers without questions. Does not establish hotspot coverage. */
    internal constructor(
        languages: Set<String>,
        visibleIds: Map<Int, List<String>>,
        policies: Map<String, AltText>,
        resolve: (Int, String, Int, String) -> AltText.Image?,
    ) : this(languages, visibleIds, policies, emptyMap(), resolve)

    internal constructor(
        languages: Set<String>,
        visibleIds: Map<Int, List<String>>,
        policies: Map<String, AltText>,
        packs: Map<Int, EpisodePack>,
        questions: List<AltText.Question>,
        resolve: (Int, String, Int, String) -> AltText.Image?,
    ) : this(languages, visibleIds, policies, AltText.requiredRegions(visibleIds, packs, questions), resolve)

    private val declared = languages.toSet()
    private val episodes = visibleIds.mapValues { it.value.toList() }
    private val rules = policies.toMap()

    public val languages: Set<String> get() = declared.toSet()
    public val visibleIds: Map<Int, List<String>> get() = episodes.mapValues { it.value.toList() }

    public class Finding internal constructor(
        public val episode: Int,
        public val id: String,
        public val ordinal: Int,
        public val language: String,
        public val errors: List<String>,
        public val missing: Boolean,
    )

    /** Null means incomplete evidence. Empty means a checked roster with no visible uses. */
    public fun check(): List<Finding>? {
        val targets = required ?: return null
        return AltText.checkVisible(declared, episodes, rules, targets, resolve)?.map { row ->
            Finding(
                row.episode, row.id, row.ordinal, row.language,
                row.result.errors.map { it.code.name }, row.result.writingBrief.any { it.required },
            )
        }
    }
}
