package studio.script.compiler.report

import studio.kernel.Graphemes
import studio.kernel.StoryInstant
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bindSeason
import studio.script.compiler.book.TimelineStep
import studio.script.compiler.check.PeopleLines
import studio.script.compiler.check.Presence
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.TwoPlacesCheck
import studio.script.compiler.check.guard
import studio.script.compiler.lower.player
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.Gap
import studio.script.model.story.LaneId
import studio.script.model.story.gaps

/**
 * Where the script puts everybody, one page for each episode: who is where at which minute, for how long nobody speaks for
 * somebody, and what cannot both be true. It says what the player shall find out, so it is for the writer alone.
 */
public class DaysReport(
    source: TitleSource,
    season: CheckedSeason,
) {
    private val book = TimelineStep.of(source, source.manifest.seasons.map { bindSeason(source, it, false) }).book
    private val input = SeasonInput(source, season.tree, season.episodes, season.books, book)
    private val lines = PeopleLines(input, book)

    /** What the book says of a message stands for the message itself. */
    private val seen =
        lines.all.filter { one ->
            one.stated != null || lines.all.none { it.stated != null && it.fact.at == one.fact.at && it.says(one) }
        }
    private val clashes =
        TwoPlacesCheck(input, book).run { both(every()) }.groupBy { (found, _) -> lines.episode(found.second) }
    private val names =
        book?.places.orEmpty() + season.episodes.flatMap { it.pack.places.entries }.associate { it.toPair() }
    private val order =
        source.cast.contacts
            .sortedByDescending { it.id == source.player }
            .map { LaneId(it.id.value) }

    /** By the number of the episode. */
    public val pages: Map<Int, String> =
        input.episodes.withIndex().associate { (index, episode) ->
            episode.pack.header.episode to page(index, episode.pack)
        }

    private fun page(
        index: Int,
        pack: EpisodePack,
    ): String =
        buildString {
            appendLine("# Everybody's day · episode ${pack.header.episode} · ${pack.header.name}")
            appendLine("${pack.header.date} · for the writer alone")
            val people = seen.filter { lines.episode(it) == index }.groupBy { it.fact.lane }
            for (lane in order + (people.keys - order.toSet())) {
                val day = people[lane] ?: continue
                appendLine("\n## ${lines.name(lane)}")
                rows(day, pack).forEach { appendLine("- $it") }
            }
            clashes[index]?.let { found ->
                appendLine("\n## What cannot both be true")
                for ((clash, words) in found) {
                    appendLine("- ${words.replace("\n", "\n  ")}")
                    if (clash.isMeant) appendLine("  A question asks for these two.")
                }
            }
        }

    /** His stretches by time, and the silences between them at the place where they begin. */
    private fun rows(
        day: List<Presence>,
        pack: EpisodePack,
    ): List<String> {
        val stays = mutableListOf<MutableList<Presence>>()
        for (one in day.sortedBy { it.fact.at }) {
            val before = stays.lastOrNull()?.last()
            if (before != null && before.goesOn(one, pack)) stays.last().add(one) else stays.add(mutableListOf(one))
        }
        val silences = day.map { it.fact }.gaps(AN_HOUR)
        val said = stays.map { it.first().fact.at to stay(it, pack) } + silences.map { it.at to silence(it, pack) }
        return said.sortedBy { (at, _) -> at }.map { (_, words) -> words }
    }

    private fun Presence.says(other: Presence): Boolean =
        fact.lane == other.fact.lane && fact.source is Target.Message && words == other.words

    /** One stay is one place on one road, without an hour of silence in it. */
    private fun Presence.goesOn(
        next: Presence,
        pack: EpisodePack,
    ): Boolean =
        fact.place == next.fact.place && road(pack) == next.road(pack) &&
            listOf(fact, next.fact).gaps(AN_HOUR).isEmpty()

    private fun stay(
        stay: List<Presence>,
        pack: EpisodePack,
    ): String {
        val first = stay.first()
        val from = first.fact.at.said(pack)
        val until = stay.maxOf { it.fact.until }.said(pack)
        val about = if (stay.any { it.fact.about > NONE }) "about " else ""
        val words = Graphemes.take(first.words, QUOTE).let { if (it == first.words) it else "${it.trimEnd()}…" }
        return listOfNotNull(
            about + if (from == until) from else "$from to $until",
            first.fact.place?.let { names[it] ?: it.value }
                ?: if (first.fact.source is Target.Message) "writes" else "no place",
            words,
            "${first.ref.file.substringAfterLast('/')} line ${first.ref.line}",
            "and ${stay.size.dec()} more".takeIf { stay.size > ONE },
            first.road(pack)?.let { "only with $it" },
        ).joinToString(" · ")
    }

    private fun silence(
        gap: Gap,
        pack: EpisodePack,
    ): String {
        val hours = "${gap.minutes / AN_HOUR} h ${gap.minutes % AN_HOUR} min"
        return "**${gap.at.said(pack)} to ${gap.until.said(pack)} · nobody speaks for these $hours**"
    }

    private fun Presence.road(pack: EpisodePack) = spot?.let { pack.guard(it.pc) }

    /** The day stands at the top of the page. Another day is named. */
    private fun StoryInstant.said(pack: EpisodePack) = if (date == pack.header.date) "$clock" else "$date, $clock"

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val AN_HOUR = 60
        const val QUOTE = 64
    }
}
