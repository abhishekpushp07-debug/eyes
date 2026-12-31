package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.compiler.assets.ClipKind
import studio.script.compiler.bind.ClipLine
import studio.script.compiler.bind.timedRows
import studio.script.compiler.report.videoBudget
import studio.script.model.OpeningFilm

/** Title inventory. Bytes are the complete local file size, duration rounded up to milliseconds. */
internal data class FilmSource(val kind: ClipKind, val durationMs: Long, val bytes: Long)

internal data class FilmCheck(
    val film: OpeningFilm? = null,
    val error: String? = null,
    val rows: List<ClipLine> = emptyList(),
)

// A custom map comparator may equate two different asset IDs.
private fun <T> Map<AssetId, T>.exact(id: AssetId) = entries.singleOrNull { it.key == id }?.value

/** Resolve aliases first. Include every script, question, pin and binding across all episodes. */
internal fun checkFilm(
    section: List<Pair<String, AssetId>>?,
    titleMovies: Map<AssetId, FilmSource>,
    words: Map<AssetId, String>,
    descriptions: Map<AssetId, String>,
    storyReferences: Collection<AssetId>,
): FilmCheck {
    if (section == null) return FilmCheck()
    val fields = section.toMap()
    if (fields.size != section.size || fields.keys.any { it !in setOf("asset", "words", "seen") }) {
        return FilmCheck(error = "FILM_INVALID")
    }
    val asset = fields["asset"] ?: return FilmCheck(error = "FILM_INVALID")
    val source = titleMovies.exact(asset)
    if (asset.value.isBlank() || source == null || source.kind != ClipKind.FILM ||
        source.durationMs <= 0 || source.bytes <= 0) return FilmCheck(error = "FILM_INVALID")
    if (source.durationMs > ClipKind.FILM.seconds * 1000L) return FilmCheck(error = "FILM_TOO_LONG")
    if (!videoBudget(emptyList(), source.bytes, release = true).passed) return FilmCheck(error = "FILM_TOO_LARGE")

    val wordsId = fields["words"]
    if (wordsId == null || wordsId.value.isBlank() || wordsId == asset) return FilmCheck(error = "CLIP_WORDS_MISSING")
    val speech = words.exact(wordsId)
    if (speech.isNullOrBlank()) return FilmCheck(error = "CLIP_WORDS_MISSING")
    val seen = fields["seen"]
    if (seen == null || seen.value.isBlank() || seen == asset || seen == wordsId) {
        return FilmCheck(error = "CLIP_SEEN_MISSING")
    }
    val description = descriptions.exact(seen)
    if (description.isNullOrBlank()) return FilmCheck(error = "CLIP_SEEN_MISSING")
    if (storyReferences.any { it == asset || it == wordsId || it == seen }) {
        return FilmCheck(error = "FILM_IS_NOT_EVIDENCE")
    }
    val rows = timedRows(source.durationMs, speech, description, spoken = true) { return FilmCheck(error = it) }
    return FilmCheck(OpeningFilm(asset, wordsId, seen), rows = rows)
}
