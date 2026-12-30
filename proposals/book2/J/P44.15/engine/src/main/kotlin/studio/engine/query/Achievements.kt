package studio.engine.query

import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.of

/** Legacy, unbound observations only. Supply the answered offers in replay order. */
internal fun earnedFirstUses(
    episode: Int,
    rules: Map<String, Skill>,
    visits: Map<HelpStats.Visit, Interaction>,
    stats: HelpStats,
    already: Set<String>,
): Set<String> = earnedFirstUses(episode, rules, visits, stats, already, null, visits.keys.toList())

/** Bind offers and the independent replay order to the original episode run on the engine writer. */
internal fun earnedFirstUses(
    episode: Int,
    rules: Map<String, Skill>,
    visits: Map<HelpStats.Visit, Interaction>,
    stats: HelpStats,
    already: Set<String>,
    expectedRun: HelpStats.Run?,
    order: List<HelpStats.Visit>,
): Set<String> {
    val prior = already.toSet()
    val replay = order.toList()
    if (!stats.matches(episode, replay, expectedRun)) return prior
    val offered = visits.toMap()
    val used = mutableSetOf<Skill>()
    for (visit in replay) {
        val interaction = offered[visit] ?: return prior
        used.addAll(Skill.of(interaction))
    }
    val result = buildSet {
        addAll(prior)
        for ((id, skill) in rules) if (skill in used) add(id)
    }
    // Borrowed offer projections and rule iterators can synchronously replace this writer.
    return if (stats.matches(episode, replay, expectedRun)) result else prior
}
