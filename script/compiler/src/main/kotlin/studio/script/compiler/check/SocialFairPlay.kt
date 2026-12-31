package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ContactKind
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.EndingTable.Settled

/**
 * A story burns down, a post can be deleted, and any message can get other words, so an answer can be gone. Whoever missed
 * it must still be able to go on: on every road to a question one right answer is there to be given. What a player may
 * have kept does not count. What the story pinned for him does. The same holds for words that only a feed has said.
 */
internal object SocialFairPlay : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val lines = SeasonLines(input)
        val player =
            input.source.cast.contacts
                .find { it.kind == ContactKind.ME }
        if (player == null || (lines.feeds.isEmpty() && !input.changesWords())) return emptyList()
        val feed = FeedThings(input, lines)
        val meant = input.tree.episodes.flatMapTo(mutableSetOf()) { it.meant() }
        return feed.unnoticed() +
            input.episodes.flatMap { episode ->
                val asked =
                    episode.pack.ops.indices
                        .filter { episode.pack.ops[it] is Op.Ask }
                asked.flatMap { FeedQuestion(input, feed, episode, it).problems(player.id, meant) }
            }
    }

    private fun SeasonInput.changesWords() =
        episodes.any { part ->
            part.tables.of(EditTable.TABLE) != null ||
                part.pack.ops.any { (it as? Op.Sys)?.event?.kind == Edit.EDITED }
        }
}

/** What an answer needs: one of the [things] to be seen, or one of the other [ways] to it, such as a pin that shows it. */
private class Need(
    val things: List<FeedThing>,
    val ways: List<Fact>,
) {
    val facts: List<Fact> = things.flatMap { it.facts } + ways
}

/** What this answer is made of, down to what holds nothing else. */
internal fun Target.leaves(): List<Target> = parts().flatMap { it.leaves() }.ifEmpty { listOf(this) }

/** What [rule] says when it has all the roads. What cannot be proven is a warning and stops nobody. */
internal fun SeasonInput.onRoads(
    watched: Collection<Fact>,
    player: ContactId,
    ref: SourceRef,
    rule: (Roads) -> Problem?,
): List<Problem> =
    when (val roads = Roads.of(episodes.map { it.pack }, watched, player)) {
        is Outcome.Ok -> listOfNotNull(rule(roads.value))
        is Outcome.Err -> roads.problems.map { it.copy(severity = Severity.WARNING, ref = ref) }
    }

private class FeedQuestion(
    private val input: SeasonInput,
    private val feed: FeedThings,
    private val episode: LoweredEpisode,
    private val pc: Int,
) {
    private val pack = episode.pack
    private val place = Fact.Passed(pack.header.episode, pc)
    private val question = (pack.ops[pc] as Op.Ask).interaction
    private val def = pack.interactions[question]
    private val answers = def.options.filter { it.result == ChoiceResult.RIGHT }.flatMap { it.targets }

    /** While an optional question stays open the story runs on. Any other one waits for him. */
    private val open = pc until (pack.openUntil(pc)?.takeIf { def.resolve == Resolution.OPTIONAL } ?: pc)
    private val needs =
        answers
            .flatMap { it.leaves() }
            .toSet()
            .mapNotNull(::need)
            .toMap()
    private val things = needs.values.flatMap { it.things }
    private val inFeed = needs.any { (leaf, need) -> words(leaf) == null && need.things.any(feed::holds) }

    /** What can have set the minute he sees: the last line with a clock that nobody gets round, and those after it. */
    private val clocks =
        (pack.ops.indices.first until pc).filter { pack.ops[it].clock != null }.run {
            drop(indexOfLast { pack.guard(it) == null }.coerceAtLeast(indices.first))
        }

    private val closing = open.mapNotNull { pack.ops[it].clock }.maxOrNull()
    private val facts = needs.values.flatMap { it.facts }

    /** The moments just after a line that changes something in the feed while the question is still open to him. */
    private val changed =
        facts
            .filterIsInstance<Fact.Passed>()
            .filter { it.episode == place.episode && it.op in open }
            .map { passed(it.op.inc()) }
            .distinct()
    private val settled =
        def.options.indices
            .map { Fact.Chose(Settled(place.episode, question, it)) }
            .takeIf { changed.isNotEmpty() }
            .orEmpty()

    /** What is [meant] to have no answer is left alone, but a feed takes things away by itself and is always looked at. */
    fun problems(
        player: ContactId,
        meant: Set<SourceRef?>,
    ): List<Problem> {
        val ref = episode.sources.refs[pc]
        if (things.isEmpty() || (!inFeed && ref in meant)) return emptyList()
        val watched = facts + clocks.map(::passed) + place + changed + settled
        return input.onRoads(watched, player, ref) { roads ->
            val words =
                gone(place, roads.at(place))
                    ?: changed.firstNotNullOfOrNull { gone(it, roads.at(it).filter(::isAsked)) }
            when {
                words == null -> null
                inFeed -> Problem(ProblemCode.BIND_SOCIAL_GONE, Severity.ERROR, words, ref)
                else -> Problem(ProblemCode.STORY_ANSWER_CHANGED, Severity.WARNING, words, ref)
            }
        }
    }

    private fun isAsked(road: Road): Boolean = place in road.facts && settled.none(road.facts::contains)

    private fun gone(
        moment: Fact.Passed,
        roads: List<Road>,
    ): String? {
        val stuck = roads.mapNotNull { road -> lost(road)?.let { road to it } }
        val (road, thing) = stuck.minByOrNull { (road) -> road.turns.size } ?: return null
        val some = stuck.size < roads.size || pack.guard(moment.op) !in listOf(null, pack.guard(pc))
        val why = checkNotNull(thing.lacking(road, minute(road)))
        val where =
            listOfNotNull("on every road".takeIf { some }, "until it closes".takeIf { moment != place })
                .ifEmpty { listOf("any more") }
                .joinToString(" ")
        val example = if (some) RoadWords(input.episodes).example(road) else ""
        val alone = needs.entries.find { (_, need) -> thing in need.things }?.let { words(it.key) }
        val advice =
            when {
                inFeed -> "$ADVICE."
                alone != null -> "It alone says '$alone'. $ADVICE, or let somebody say it again. $MEANT"
                else -> "$CHAT_ADVICE. $MEANT"
            }
        return "\"${def.prompt}\" cannot be answered $where: ${thing.name} $why. $advice$example"
    }

    /** What went or was changed when no answer is left on this road, or null when he can give one. */
    private fun lost(road: Road): FeedThing? {
        val missing = answers.map { it.missing(road) }
        if (missing.any { it.isEmpty() }) return null
        return missing.flatten().firstNotNullOfOrNull { it.things.firstOrNull() }
    }

    /**
     * Null when he has it from the start. Whoever still sees the source of a pin can keep it and has the pin. What comes to
     * everybody while he is still asked is in time.
     */
    private fun need(leaf: Target): Pair<Target, Need>? {
        val (things, ways) = shown(leaf)
        if (things.isNotEmpty()) return leaf to Need(things, ways)
        val from = feed.brought(leaf, place)
        val sure = from.filter { it.guard == null || it.guard == pack.guard(pc) }
        val waits = sure.any { it.place.episode == place.episode && it.place.op in open }
        return if (from.isEmpty() || waits) null else leaf to Need(emptyList(), from.map { it.fact })
    }

    /** What shows it and can be gone by now, and what gives it to him all the same. */
    private fun shown(leaf: Target): Pair<List<FeedThing>, List<Fact>> {
        val (things, ways) =
            words(leaf)?.let { feed.saying(it, episode.sources.refs[pc]) }
                ?: (feed.things(leaf) to emptyList())
        val pins = if (leaf is Target.Pin) setOf(leaf.id) else feed.pins(things)
        return things to pins.map(Fact::Held) + ways
    }

    private fun FeedThings.things(leaf: Target) = if (leaf is Target.Pin) shownBy(leaf.id) else things(leaf, place)

    /** What he has to know for an answer that he types or takes from a list. Null when he hands something in. */
    private fun words(leaf: Target): String? =
        when (leaf) {
            is Target.Text -> leaf.folded
            is Target.Pick -> def.options.find { leaf in it.targets }?.label
            else -> null
        }

    /** All that this answer lacks on the road. Nothing when he can give it. */
    private fun Target.missing(road: Road): List<Need> {
        needs[this]?.let { need -> return listOf(need).filterNot { it.isMet(road) } }
        val absent = parts().map { it.missing(road) }.filter { it.isNotEmpty() }
        return if (this is SetOf && items.size - absent.size >= enough) emptyList() else absent.flatten()
    }

    private fun Need.isMet(road: Road): Boolean =
        ways.any(road.facts::contains) || things.any { it.lacking(road, minute(road)) == null }

    private fun minute(road: Road): StoryInstant? {
        val now = clocks.lastOrNull { passed(it) in road.facts }?.let { pack.ops[it].clock } ?: pack.firstAuthoredTime
        return listOfNotNull(now, closing).maxOrNull()
    }

    private fun passed(op: Int) = Fact.Passed(place.episode, op)

    private companion object {
        const val ADVICE =
            "Let it stay longer as it is, ask earlier, or pin it for the player with a + line " +
                "on every road that leads here"
        const val CHAT_ADVICE =
            "Nobody has to have kept it. Ask before the change, or give the question a second right answer " +
                "that stands on every road that leads here"
    }
}
