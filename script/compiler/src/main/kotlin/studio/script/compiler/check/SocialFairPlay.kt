package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.PinId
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
import studio.script.model.story.EndingTable.Settled

/**
 * A story burns down, a post can be deleted or get other words, so an answer can be gone. Whoever missed it must still
 * be able to go on: on every road to a question one right answer is there to be given. What a player may have kept does
 * not count. What the story pinned for him does.
 */
internal object SocialFairPlay : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val lines = SeasonLines(input)
        val player =
            input.source.cast.contacts
                .find { it.kind == ContactKind.ME }
        if (lines.feeds.isEmpty() || player == null) return emptyList()
        val feed = FeedThings(input, lines)
        return feed.unnoticed() +
            input.episodes.flatMap { episode ->
                val asked =
                    episode.pack.ops.indices
                        .filter { episode.pack.ops[it] is Op.Ask }
                asked.flatMap { FeedQuestion(input, feed, episode, it).problems(player.id) }
            }
    }
}

/** What an answer needs of the feed: one of the [things] to be seen, or one of the [pins] that show it to be held. */
private class Need(
    val things: List<FeedThing>,
    val pins: Set<PinId>,
) {
    val facts: List<Fact> = things.flatMap { it.facts } + pins.map(Fact::Held)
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
    private val needs =
        answers
            .flatMap { it.leaves() }
            .toSet()
            .mapNotNull(::need)
            .toMap()

    /** What can have set the minute he sees: the last line with a clock that nobody gets round, and those after it. */
    private val clocks =
        (pack.ops.indices.first until pc).filter { pack.ops[it].clock != null }.run {
            drop(indexOfLast { pack.guard(it) == null }.coerceAtLeast(indices.first))
        }

    /** While an optional question stays open the story runs on. Any other one waits for him. */
    private val open = pc until (pack.openUntil(pc)?.takeIf { def.resolve == Resolution.OPTIONAL } ?: pc)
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

    fun problems(player: ContactId): List<Problem> {
        if (needs.isEmpty()) return emptyList()
        val ref = episode.sources.refs[pc]
        val watched = facts + clocks.map(::passed) + place + changed + settled
        return input.onRoads(watched, player, ref) { roads ->
            val words =
                gone(place, roads.at(place))
                    ?: changed.firstNotNullOfOrNull { gone(it, roads.at(it).filter(::isAsked)) }
            words?.let { Problem(ProblemCode.BIND_SOCIAL_GONE, Severity.ERROR, it, ref) }
        }
    }

    private fun isAsked(road: Road): Boolean = place in road.facts && settled.none(road.facts::contains)

    private fun gone(
        moment: Fact.Passed,
        roads: List<Road>,
    ): String? {
        val stuck = roads.filter { road -> answers.all { it.missing(road) != null } }
        val road = stuck.minByOrNull { it.turns.size } ?: return null
        val need = checkNotNull(answers.first().missing(road))
        val thing = need.things.first()
        val some = stuck.size < roads.size || pack.guard(moment.op) !in listOf(null, pack.guard(pc))
        val why = checkNotNull(thing.lacking(road, minute(road)))
        val where =
            listOfNotNull("on every road".takeIf { some }, "until it closes".takeIf { moment != place })
                .ifEmpty { listOf("any more") }
                .joinToString(" ")
        val example = if (some) RoadWords(input.episodes).example(road) else ""
        return "\"${def.prompt}\" cannot be answered $where: ${thing.name} $why. $ADVICE.$example"
    }

    /** Null when this is nothing of a feed. Whoever still sees the source of a pin can keep it and has the pin. */
    private fun need(leaf: Target): Pair<Target, Need>? {
        val need =
            if (leaf is Target.Pin) {
                feed.shownBy(leaf.id).takeIf { it.isNotEmpty() }?.let { Need(it, setOf(leaf.id)) }
            } else {
                feed.things(leaf, place).takeIf { it.isNotEmpty() }?.let { Need(it, feed.pins(it)) }
            }
        return need?.let { leaf to it }
    }

    /** What this answer lacks on the road, or null when he can give it. */
    private fun Target.missing(road: Road): Need? {
        needs[this]?.let { need -> return need.takeUnless { it.isMet(road) } }
        val absent = parts().mapNotNull { it.missing(road) }
        return absent.firstOrNull()?.takeUnless { this is SetOf && items.size - absent.size >= enough }
    }

    private fun Need.isMet(road: Road): Boolean =
        pins.any { Fact.Held(it) in road.facts } || things.any { it.lacking(road, minute(road)) == null }

    private fun minute(road: Road): StoryInstant? {
        val now = clocks.lastOrNull { passed(it) in road.facts }?.let { pack.ops[it].clock } ?: pack.firstAuthoredTime
        return listOfNotNull(now, closing).maxOrNull()
    }

    private fun passed(op: Int) = Fact.Passed(place.episode, op)

    private companion object {
        const val ADVICE =
            "Let it stay longer as it is, ask earlier, or pin it for the player with a + line " +
                "on every road that leads here"
    }
}
