package studio.script.compiler.report

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.CheckedSeason
import studio.script.compiler.ast.Item
import studio.script.compiler.check.Deed
import studio.script.compiler.check.Fact.Passed
import studio.script.compiler.check.FlagWorlds
import studio.script.compiler.check.Holding
import studio.script.compiler.check.LedgerLines
import studio.script.compiler.check.LedgerReading
import studio.script.compiler.check.LedgerRows
import studio.script.compiler.check.Moment
import studio.script.compiler.check.ReadRoad
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.Speech
import studio.script.compiler.check.named
import studio.script.compiler.check.said
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.Op
import studio.script.model.story.Fact
import studio.script.model.story.Held
import studio.script.model.story.LedgerBook
import studio.script.model.story.LedgerTable
import studio.script.model.story.gaps

/**
 * Who learned what by which line, who acts on it, and who had each thing in his hands. For the writer alone: the page
 * says what a fact is, so the spoiler scan refuses a pack that holds any of it.
 */
public object LedgerReport {
    /** The page of one season, or what is wrong with the ledger. Empty when the title has none. */
    public fun of(
        source: TitleSource,
        season: CheckedSeason,
    ): Outcome<String> {
        val book = season.books.of(LedgerBook.TABLE) ?: return season.unread()
        val input = SeasonInput(source, season.tree, season.episodes, season.books)
        return LedgerReading(input, book).read().flatMap { rows ->
            val lines = LedgerLines(input, book)
            if (lines.problems.isEmpty()) {
                Outcome.Ok(LedgerPage(input, lines, rows).of(book.value.fact))
            } else {
                Outcome.Err(lines.problems)
            }
        }
    }

    /** A ledger that cannot be read is not the same as none. */
    private fun CheckedSeason.unread(): Outcome<String> {
        val faults =
            problems.filter {
                it.severity == Severity.ERROR && it.ref?.file == "book/${LedgerTable.NAME}.toml"
            }
        return if (faults.isEmpty()) Outcome.Ok("") else Outcome.Err(faults)
    }
}

private class LedgerPage(
    private val input: SeasonInput,
    private val lines: LedgerLines,
    private val rows: LedgerRows,
) {
    private val talk = lines.talk
    private val worlds = FlagWorlds(input, talk.player)
    private val names =
        input.source.cast.contacts
            .associate { it.id to it.name }
    private val script =
        input.tree.episodes
            .flatMap { it.ast?.items.orEmpty() }
            .associate { it.ref to it.words() }

    private data class Hours(
        val who: String?,
        val from: StoryInstant,
        val until: StoryInstant?,
    )

    fun of(facts: List<Fact>): String {
        val things = rows.hands.groupBy { it.held.thing }.values
        val page =
            listOf("# ${input.tree.season.name}: who knows what") + facts.flatMap(::fact) + things.flatMap(::held)
        return page.joinToString("\n", postfix = "\n")
    }

    private fun fact(fact: Fact): List<String> {
        val told = lines.told.filter { it.fact == fact.id }.map { it.speech }
        val learned = told.sortedWith(compareBy(nullsFirst()) { it.at }).flatMap(::learned).distinct()
        val acts =
            lines.acts
                .filter { it.fact == fact.id }
                .sortedBy { it.at }
                .flatMap { acts(it, told) }
        val head = "\n## ${fact.id.value}${" (a lie)".takeIf { fact.lie }.orEmpty()}\n${fact.words}"
        return listOf(head, "\nLearned") + learned + "\nActs on it" + acts
    }

    private fun learned(speech: Speech): List<String> {
        val at = speech.at ?: return emptyList()
        val readers = lines.readable.roads(speech).filter { it.person != speech.from && it.given.canBe() }
        return listOf(line(at, speech.ref)) +
            readers.map { road ->
                val later = ", from ${stamp(op(road))} on".takeIf { op(road) != at.op }.orEmpty()
                "  - ${names[road.person]}, ${way(road, speech)}$later, ${road.given?.let { "if $it" } ?: "always"}"
            }
    }

    private fun way(
        road: ReadRoad,
        speech: Speech,
    ): String =
        when {
            road.watch != null -> "reads along (${road.watch})"
            speech.thread == null -> "was there"
            else -> "in the conversation"
        }

    private fun acts(
        deed: Deed,
        told: List<Speech>,
    ): List<String> {
        val chapter = talk.chapter(deed.at.op)
        val given = talk.given(deed.at)
        val where = given.takeIf { it.isNotEmpty() }?.let { ", if ${FlagExpr(it)}" }.orEmpty()
        return listOf(line(deed.at, deed.ref) + where) +
            deed.who.flatMap { who ->
                val roads = told.flatMap(lines.readable::roads).filter { it.person == who && op(it) < deed.at.op }
                val flags = (roads.flatMap { it.given?.terms.orEmpty() } + given).map { it.flag }.toSet()
                byWorld(flags, Passed(chapter.number, deed.at.op - chapter.ops.first)) { world ->
                    val first = roads.filter { it.given?.holds(world) != false }.minOfOrNull(::op)
                    listOf(first?.let { "learned it ${lasting(it, deed.at.op)}" } ?: "has not learned it yet")
                }.map { (where, words) -> "  - ${names[who]} ${words.single()}${where?.let { ", if $it" }.orEmpty()}" }
            }
    }

    private fun held(hands: List<Holding>): List<String> {
        val all = hands.map { it.held }
        val of = if (hands.first().thing) "whose hands" else "whose eyes"
        val flags = all.flatMap { it.given?.flags.orEmpty() }.toSet()
        return listOf("\n## ${all.first().thing}: $of") +
            byWorld(flags) { hours(all, it) }.flatMap { (where, rows) ->
                listOfNotNull(where?.let { "\nIf $it:" }) + rows.map { "- $it" }
            }
    }

    /** Neighbouring rows of one person are one stretch. */
    private fun hours(
        all: List<Held>,
        world: Set<FlagId>,
    ): List<String> {
        val held = all.filter { it.given?.holds(world) != false }.map { Hours(names[it.by], it.from, it.until) }
        val free = all.gaps(all.first().thing, world).map { Hours("nobody", it.from, it.until) }
        val stretches = mutableListOf<Hours>()
        for (next in (held + free).sortedBy { it.from }) {
            val last = stretches.lastOrNull()?.takeIf { it.who == next.who && it.until == next.from }
            if (last != null) stretches.removeLast()
            stretches.add(next.copy(from = last?.from ?: next.from))
        }
        return stretches.map { "${it.from.words()} ${it.end()}: ${it.who}" }
    }

    private fun Hours.end(): String {
        val end = until ?: return "until now"
        return "to ${if (end.date == from.date) end.clock else end.words()}"
    }

    /** What is said of the worlds with these [flags], each time with the worlds in which it is so, if not in all of them. */
    private fun byWorld(
        flags: Set<FlagId>,
        at: Passed? = null,
        say: (Set<FlagId>) -> List<String>,
    ): List<Pair<String?, List<String>>> {
        val said =
            worlds
                .of(flags, at)
                .getOrNull()
                .orEmpty()
                .groupBy(say)
        if (said.isEmpty()) return listOf(null to listOf("is in too many worlds to tell"))
        return said.map { (words, where) ->
            val others = said.filterKeys { it != words }.values.flatten()
            val names = where.map { "${it.named(flags).terms.shortest(others)}" }.distinct()
            names.joinToString(" or ").takeIf { others.isNotEmpty() } to words
        }
    }

    /** As few flags as it takes to tell this world from the [others], and rather those that stand in it. */
    private fun List<FlagExpr.Term>.shortest(others: List<Set<FlagId>>): FlagExpr =
        sortedByDescending { it.negated }.fold(FlagExpr(this)) { kept, term ->
            val rest = kept.terms - term
            if (rest.isEmpty() || others.any(FlagExpr(rest)::holds)) kept else FlagExpr(rest)
        }

    /** Two answers can exclude each other without a word about it in the script. */
    private fun FlagExpr?.canBe(): Boolean {
        val ways = worlds.of(this?.flags ?: return true).getOrNull()
        return ways == null || ways.any(::holds)
    }

    private fun line(
        at: Moment,
        ref: SourceRef,
    ): String {
        val answer =
            at.option?.let {
                talk
                    .step(at.op)
                    .question
                    ?.options
                    ?.get(it)
                    ?.label
            }
        val words = listOfNotNull(script[ref], answer).joinToString(" => ").replace('\n', ' ')
        return "- ${stamp(at.op)} $words (${ref.file}:${ref.line})"
    }

    private fun Item.words(): String =
        when (this) {
            is Item.Message -> "$who: $text"
            is Item.Choice -> prompt
            else -> said()
        }

    private fun stamp(op: Int): String = listOfNotNull("e${talk.chapter(op).number}", time(op)?.clock).joinToString(" ")

    private fun op(road: ReadRoad): Int =
        road.pc +
            talk.chapters
                .first { it.number == road.episode }
                .ops.first

    private fun lasting(
        from: Int,
        to: Int,
    ): String {
        val minutes = (time(to) ?: return "before") - (time(from) ?: return "before")
        return if (minutes < HOUR) "$minutes min before" else "${minutes / HOUR} h ${minutes % HOUR} min before"
    }

    /** What has no time of its own happens at the time of the line before it, but not of one in another branch. */
    private fun time(op: Int): StoryInstant? {
        val chapter = talk.chapter(op)
        val block = talk.step(op).block
        return (op downTo chapter.ops.first)
            .map(talk::step)
            .filter { it.block == null || it.block == block }
            .firstNotNullOfOrNull { it.op.time() }
            ?: input.episodes
                .first { it.pack.header.episode == chapter.number }
                .pack.firstAuthoredTime
    }

    private fun Op.time(): StoryInstant? =
        when (this) {
            is Op.Say -> at.takeIf { !meta.dated }
            is Op.Sys -> at
            is Op.Narrate -> at
            is Op.Scene -> at
            else -> null
        }

    private fun StoryInstant.words(): String = "$date $clock"

    private companion object {
        const val HOUR = 60
    }
}
