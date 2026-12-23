package studio.script.compiler.report

import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import java.nio.file.Path

@Suppress("LongParameterList")
public data class VoiceBriefRow(
    val asset: String,
    val episode: Int,
    val speaker: String,
    val seconds: Int,
    val transcript: String?,
    val direction: String,
    val warning: String?,
)

/** Voice transcripts and directions are exported only to the local report directory. */
public object VoiceBrief {
    private const val MAX_WORDS_PER_SECOND = 4
    private val spaces = Regex("\\s+")

    public fun write(
        seasons: List<SeasonTree>,
        directory: Path,
    ): List<VoiceBriefRow> {
        val rows = seasons.flatMap { tree -> tree.episodes.flatMap(::rows) }
        val cells =
            rows.map {
                listOf(
                    it.asset,
                    it.episode,
                    it.speaker,
                    it.seconds,
                    it.transcript,
                    it.direction,
                    it.warning,
                )
            }
        writeBriefCsv(
            directory.resolve("voice-brief.csv"),
            listOf("asset", "episode", "speaker", "seconds", "transcript", "direction", "warning"),
            cells,
        )
        val casting =
            rows.groupBy { it.speaker }.toSortedMap().map { (speaker, heard) ->
                listOf(speaker, heard.sumOf { it.seconds.toLong() })
            }
        writeBriefCsv(directory.resolve("voice-cast.csv"), listOf("speaker", "seconds"), casting)
        return rows
    }

    private fun rows(episode: SeasonEpisode): List<VoiceBriefRow> {
        val items = episode.ast?.items.orEmpty()
        return items.flatMapIndexed { index, item ->
            if (item !is Item.Message) return@flatMapIndexed emptyList()
            val voices =
                episode.media[item.ref]
                    ?.media
                    .orEmpty()
                    .filterIsInstance<Media.Voice>()
            val assets =
                episode.bindings.overrides.art[item.ref]
                    ?.assets
                    .orEmpty()
            voices.mapIndexed { ordinal, voice ->
                val asset = assets.getOrNull(ordinal) ?: briefAssetId("voice", episode, item.ref, ordinal.inc())
                val direction =
                    items
                        .drop(index.inc())
                        .takeWhile { it is Item.Note }
                        .filterIsInstance<Item.Note>()
                        .filterNot { it.isArt }
                        .joinToString("\n") { it.text }
                VoiceBriefRow(
                    asset,
                    episode.number,
                    item.who,
                    voice.seconds,
                    voice.transcript,
                    direction,
                    warning(voice),
                )
            }
        }
    }

    private fun warning(voice: Media.Voice): String? {
        val transcript = voice.transcript ?: return "transcript missing"
        val words = transcript.split(spaces).count { it.isNotBlank() }
        val max = voice.seconds.toLong() * MAX_WORDS_PER_SECOND
        return if (words < voice.seconds || words > max) "check words per second" else null
    }
}
