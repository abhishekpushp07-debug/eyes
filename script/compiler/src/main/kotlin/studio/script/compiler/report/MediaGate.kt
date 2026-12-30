package studio.script.compiler.report

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.assets.kilobytes
import studio.script.compiler.emit.PreparedTitle
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PackHeader
import studio.script.model.pack.PackCodec
import studio.script.model.story.FilmTable
import studio.script.model.story.WallTable

private const val HEAVIEST = 3
private const val NEARLY = 80
private const val WHOLE = 100

/**
 * Says no to an episode whose moving pictures or rooms are too heavy, or that a phone without them could not finish.
 * Every sentence names the thing, the number, the limit and the cheapest way out.
 */
internal class MediaGate(
    private val weights: MediaWeights,
) {
    fun faults(packs: List<EpisodePack>): List<MediaFault> = all(packs).filterNot { it.wrong == Wrong.NEARLY_FULL }

    /** What fits, and the next picture will not. Said early, because then a smaller file is still easy to make. */
    fun warnings(packs: List<EpisodePack>): List<MediaFault> = all(packs).filter { it.wrong == Wrong.NEARLY_FULL }

    private fun all(packs: List<EpisodePack>): List<MediaFault> {
        val rows = packs.associateWith { it.mediaRows() }
        val shown = rows.values.flatten().flatMapTo(mutableSetOf()) { it.files }
        // A torn entry has no row, so its files would be called idle although they are not.
        val idle =
            if (packs.any { it.torn().isNotEmpty() }) {
                emptyList()
            } else {
                weights.idle(shown + packs.flatMap { it.shown() })
            }
        return packs.loads().flatMap { (pack, load) ->
            episode(pack, rows.getValue(pack).filter(load::concerns), load).map { it.at(pack) }
        } +
            idle.map {
                val file = MediaThing("file", it, it)
                file.has(Wrong.IDLE_FILE, "$file is in the folder and nobody shows it. Bind it or delete it.")
            }
    }

    private fun episode(
        pack: EpisodePack,
        rows: List<MediaRow>,
        load: MediaLoad,
    ): List<MediaFault> =
        pack.torn() + rows.flatMap { things(it) + plainest(it, pack) + it.unspoken(pack) } + pack.untold() +
            pack.posters() +
            load.films.flatMap { over(film(it), setOf(it), MediaLimit.FILM, "Shorten it.", weights::large) } +
            shares(load) + pack.placeholders() + undelivered(pack)

    private fun undelivered(pack: EpisodePack): List<MediaFault> =
        pack.filmIds().filter { pack.header.release && weights.hasLarge(it) }.map {
            val sentence =
                "film $it has a large file, and no road brings it to a phone yet. Take it out of the release."
            film(it).has(Wrong.NOT_DELIVERED, sentence)
        }

    private fun things(row: MediaRow): List<MediaFault> =
        when (row.kind) {
            MediaKind.PLACE -> {
                over(row.thing, row.files, MediaLimit.PLACE, "Drop a stand or make the rounds smaller.")
            }

            MediaKind.MODEL -> {
                over(
                    row.thing,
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
    ): List<MediaFault> {
        if (row.plain.files.isEmpty()) {
            val sentence = "$row has no pictures for a phone that cannot show it. Give it stills."
            return listOf(row.thing.has(Wrong.NO_PLAIN_FORM, sentence))
        }
        return weights.absent(row).map {
            row.thing.has(Wrong.ABSENT_FILE, "$row needs $it, and the folder has none. Make it again.")
        } +
            row.unanswerable(pack).map { (question, option) ->
                val sentence =
                    "$row: option ${option.inc()} of question ${question.inc()} cannot be given in its pictures. " +
                        "Mark that thing in one of them."
                row.thing.has(Wrong.NOT_ANSWERABLE, sentence)
            }
    }

    private fun shares(load: MediaLoad): List<MediaFault> {
        val shorter = "Shorten or drop one of the heaviest."
        return over(
            Share.FILMS_SMALL.called("its films in the small size"),
            load.films,
            MediaLimit.SMALL_FILMS,
            shorter,
        ) +
            over(
                Share.FILMS_LARGE.called("its films in the large size"),
                load.films,
                MediaLimit.LARGE_FILMS,
                shorter,
                weights::large,
            ) +
            over(
                Share.EPISODE.called("what else it installs"),
                load.others,
                MediaLimit.EPISODE,
                "Make one of the heaviest smaller.",
            )
    }

    @Suppress("LongParameterList") // One sentence with five parts.
    private fun over(
        thing: MediaThing,
        ids: Set<String>,
        limit: MediaLimit,
        wayOut: String,
        weigh: (String) -> Long = weights::small,
    ): List<MediaFault> {
        val sum = ids.sumOf(weigh)
        if (sum * WHOLE < limit.bytes * NEARLY) return emptyList()
        val worst = ids.sortedByDescending(weigh).take(HEAVIEST).joinToString { "$it ${kilobytes(weigh(it))}" }
        val heaviest = if (ids.singleOrNull() == null) " Heaviest: $worst." else ""
        val weighs = "$thing weighs ${kilobytes(sum)} of ${kilobytes(limit.bytes)}"
        if (sum <= limit.bytes) return listOf(thing.has(Wrong.NEARLY_FULL, "$weighs, so little is left.$heaviest"))
        return listOf(thing.has(Wrong.TOO_HEAVY, "$weighs. $wayOut$heaviest"))
    }
}

/** What the gate says of a title that compiles. A draft hears only what will soon be too much, a release is held back. */
internal fun PreparedTitle.media(
    release: Boolean,
    holds: (PackHeader) -> Boolean = { true },
): List<Problem> {
    val gate = MediaGate(MediaWeights(assets.files))
    val packs = compilation.packs.mapNotNull { PackCodec.V1.decode(it).getOrNull() }
    val near = gate.warnings(packs).map { Problem(ProblemCode.ASSET_TOO_LARGE, Severity.WARNING, it.sentence) }
    if (!release) return near
    val later = packs.filterNot { holds(it.header) }.map { "${it.address}: " }
    return near +
        gate.faults(packs).filter { fault -> later.none(fault.sentence::startsWith) }.map {
            val code = if (it.wrong == Wrong.TOO_HEAVY) ProblemCode.ASSET_TOO_LARGE else ProblemCode.ASSET_INVALID
            Problem(code, Severity.ERROR, it.sentence)
        }
}

/** Question and option, counted from nought, that need the better form of this row. */
internal fun MediaRow.unanswerable(pack: EpisodePack): List<Pair<Int, Int>> =
    questions.flatMap { question ->
        val options = pack.interactions[question].options
        options.indices.filter { isAbout(options[it]) && options[it].targets.none(::gives) }.map { question to it }
    }

internal fun EpisodePack.films(): FilmTable = FilmTable.TABLE.of(this) ?: FilmTable()

internal fun EpisodePack.walls(): WallTable = WallTable.TABLE.of(this) ?: WallTable()

internal fun EpisodePack.filmIds(): Set<String> = films().films.mapTo(mutableSetOf()) { it.id.value }

internal fun EpisodePack.shown(): Set<String> = header.assetRefs.mapTo(mutableSetOf()) { it.id }
