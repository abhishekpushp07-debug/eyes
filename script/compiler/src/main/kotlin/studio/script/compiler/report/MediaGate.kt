package studio.script.compiler.report

import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.assets.kilobytes
import studio.script.model.ir.EpisodePack
import studio.script.model.story.FilmTable
import studio.script.model.story.WallTable
import studio.script.model.story.placeEntries
import studio.script.model.story.planEntries
import studio.script.model.story.tables

private const val HEAVIEST = 3

/**
 * Says no to an episode whose moving pictures or rooms are too heavy, or that a phone without them could not finish.
 * Every sentence names the thing, the number, the limit and the cheapest way out.
 */
internal class MediaGate(
    private val weights: MediaWeights,
) {
    fun faults(packs: List<EpisodePack>): List<String> {
        val rows = packs.associateWith { it.mediaRows() }
        val shown = rows.values.flatten().flatMapTo(mutableSetOf()) { it.files }
        // A torn entry has no row, so its files would be called idle although they are not.
        val idle =
            if (packs.any { it.torn().isNotEmpty() }) {
                emptyList()
            } else {
                weights.idle(shown + packs.flatMap { it.shown() })
            }
        return rows.flatMap { (pack, own) -> episode(pack, own).map { "${pack.address}: $it" } } +
            idle.map { "$it is in the folder and nobody shows it. Bind it or delete it." }
    }

    private fun episode(
        pack: EpisodePack,
        rows: List<MediaRow>,
    ): List<String> =
        pack.torn() + rows.flatMap { things(it) + plainest(it, pack) + it.unspoken(pack) } + pack.posters() +
            pack.filmIds().flatMap { over("film $it", setOf(it), MediaLimit.FILM, "Shorten it.", weights::large) } +
            shares(pack, rows) + pack.placeholders()

    private fun things(row: MediaRow): List<String> =
        when (row.kind) {
            MediaKind.PLACE -> {
                over("$row", row.files, MediaLimit.PLACE, "Drop a stand or make the rounds smaller.")
            }

            MediaKind.MODEL -> {
                over(
                    "$row",
                    setOf(row.item),
                    MediaLimit.OBJECT,
                    "Use fewer triangles or a smaller picture on it.",
                )
            }

            MediaKind.FILM, MediaKind.WALL -> {
                emptyList()
            }
        }

    private fun plainest(
        row: MediaRow,
        pack: EpisodePack,
    ): List<String> {
        if (row.plain.files.isEmpty()) {
            return listOf("$row has no pictures for a phone that cannot show it. Give it stills.")
        }
        return weights.absent(row).map { "$row needs $it, and the folder has none. Make it again." } +
            row.unanswerable(pack).map { (question, option) ->
                "$row: option ${option.inc()} of question ${question.inc()} cannot be given in its pictures. " +
                    "Mark that thing in one of them."
            }
    }

    private fun shares(
        pack: EpisodePack,
        rows: List<MediaRow>,
    ): List<String> {
        val films = pack.filmIds()
        val rest = pack.shown() + rows.flatMap { it.files } - films
        val shorter = "Shorten or drop one of the heaviest."
        return over("its films in the small size", films, MediaLimit.SMALL_FILMS, shorter) +
            over("its films in the large size", films, MediaLimit.LARGE_FILMS, shorter, weights::large) +
            over("everything but films", rest, MediaLimit.REST, "Make one of the heaviest smaller.")
    }

    @Suppress("LongParameterList") // One sentence with five parts.
    private fun over(
        what: String,
        ids: Set<String>,
        limit: MediaLimit,
        wayOut: String,
        weigh: (String) -> Long = weights::small,
    ): List<String> {
        val sum = ids.sumOf(weigh)
        if (sum <= limit.bytes) return emptyList()
        val worst = ids.sortedByDescending(weigh).take(HEAVIEST).joinToString { "$it ${kilobytes(weigh(it))}" }
        val heaviest = if (ids.singleOrNull() == null) " Heaviest: $worst." else ""
        return listOf("$what weighs ${kilobytes(sum)} of ${kilobytes(limit.bytes)}. $wayOut$heaviest")
    }
}

/** Question and option, counted from nought, that need the better form of this row. */
internal fun MediaRow.unanswerable(pack: EpisodePack): List<Pair<Int, Int>> =
    questions.flatMap { question ->
        val options = pack.interactions[question].options
        options.indices.filter { isAbout(options[it]) && options[it].targets.none(::gives) }.map { question to it }
    }

/** What is written in the tables and does not hold together. The phone would leave it out without a word. */
private fun EpisodePack.torn(): List<String> {
    val films = FilmTable.read(tables[FilmTable.NAME])
    val walls = WallTable.read(tables[WallTable.NAME])
    val unread = listOf(placeEntries(), planEntries(), films, walls).flatMap { it.problemsOrEmpty() }.map { it.message }
    val known = films.getOrNull() ?: FilmTable()
    return unread + known.faults() + walls.getOrNull()?.faults(known).orEmpty()
}

internal fun EpisodePack.films(): FilmTable = FilmTable.read(tables[FilmTable.NAME]).getOrNull() ?: FilmTable()

internal fun EpisodePack.filmIds(): Set<String> = films().films.mapTo(mutableSetOf()) { it.id.value }

internal fun EpisodePack.shown(): Set<String> = header.assetRefs.mapTo(mutableSetOf()) { it.id }

/** The poster stands in the chat before anybody asks. It must not be the very moment that is asked for. */
private fun EpisodePack.posters(): List<String> =
    films().films.filter { film -> film.words.seen.any { it.still == film.stills.poster } }.map {
        "the poster of ${it.id} is also the still of one of its moments, so it gives that moment away. Take another."
    }

private fun EpisodePack.placeholders(): List<String> =
    header.assetRefs.filter { header.release && it.placeholder }.map { "${it.kind} ${it.id} is still a placeholder." }
