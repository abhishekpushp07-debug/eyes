package studio.script.compiler.report

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.kernel.Hash
import studio.script.compiler.assets.MediaLimit
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack

private const val ASSETS = "assets/"

/** Scripts and tables of the title, the only files of an index that are neither film nor picture nor sound. */
private const val TEXTS = "text_bytes"
private val known = Json { ignoreUnknownKeys = true }
private val unplain = Regex("[^A-Za-z0-9_.:/#-]")
private val unfirst = Regex("^[^A-Za-z0-9]+")

/** The three weights of an episode. `limit_episode_bytes` in the same report is what `episode_bytes_1` may be. */
internal enum class Share(
    val limit: MediaLimit,
) {
    EPISODE(MediaLimit.EPISODE),
    FILMS_SMALL(MediaLimit.SMALL_FILMS),
    FILMS_LARGE(MediaLimit.LARGE_FILMS),
    ;

    val id: String = "${name.lowercase()}_bytes"

    fun called(words: String): MediaThing = MediaThing("episode", id, words)
}

/** What the compiler wrote beside a compiled title: every file that a phone installs, and how much it weighs. */
@Serializable
private class Index(
    val files: List<Entry>,
) {
    @Serializable
    class Entry(
        val path: String,
        val size: Long,
        val sha256: String,
    )
}

/**
 * `media.json`, the report of P75.02 for the gate of the season. That page is public and the story is not, so this holds
 * names and numbers and never a sentence. [seen] counts the files of the index that the sources still give: one that has
 * changed since the build is missing from it, and the gate waits.
 */
@Serializable
@Suppress("LongParameterList") // The seven fields of the form.
internal class MediaCount(
    val report: String,
    val title: String,
    val hash: String,
    val engine: String,
    val seen: Int,
    val faults: List<Row>,
    val numbers: Map<String, Long>,
) {
    @Serializable
    data class Row(
        val kind: String,
        val id: String,
        val episode: Int,
        val what: String,
    )

    fun json(): String = CanonicalJson.encode(serializer(), this).decodeToString()

    companion object {
        /**
         * [index] is the `index.json` of the compiled title, [engine] what `season_reports.py --engine` says, [digests] every
         * file that the sources give now.
         */
        @Suppress("LongParameterList")
        fun of(
            found: MediaFound,
            index: ByteArray,
            engine: String,
            digests: Set<String>,
        ): MediaCount {
            val files = known.decodeFromString(Index.serializer(), index.decodeToString()).files
            val texts = files.filterNot { it.path.startsWith(ASSETS) }
            return MediaCount(
                report = "media",
                title =
                    found.packs
                        .first()
                        .header.title.value,
                hash = Hash.sha256(index).hex,
                engine = engine.plain(),
                seen = files.count { it.sha256 in digests },
                faults = found.faults.map(::row).distinct(),
                numbers = found.shares() + limits() + (TEXTS to texts.sumOf { it.size }),
            )
        }

        private fun limits(): Map<String, Long> =
            Share.entries.associate { "limit_${it.id}" to it.limit.bytes } + others()

        private fun others(): Map<String, Long> =
            (MediaLimit.entries - Share.entries.map { it.limit }.toSet())
                .associate { "limit_${it.name.lowercase()}_bytes" to it.bytes }

        private fun row(fault: MediaFault) =
            with(fault) { Row(thing.kind.plain(), thing.id.plain(), episode, wrong.name.lowercase()) }

        private fun String.plain() = replace(unplain, "_").replace(unfirst, "").ifEmpty { "unnamed" }
    }
}

/** All that was read and weighed for one report, and what is wrong with it. */
internal class MediaFound(
    val packs: List<EpisodePack>,
    val weights: MediaWeights,
    val faults: List<MediaFault>,
) {
    fun shares(): Map<String, Long> =
        packs
            .loads()
            .flatMap { (pack, load) ->
                val sums =
                    mapOf(
                        Share.EPISODE to load.others.sumOf(weights::small),
                        Share.FILMS_SMALL to load.films.sumOf(weights::small),
                        Share.FILMS_LARGE to load.films.sumOf(weights::large),
                    )
                sums.map { (share, bytes) -> "${share.id}_${pack.header.episode}" to bytes }
            }.toMap()
}
