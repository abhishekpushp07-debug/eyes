package studio.engine.query

import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.of

/** P44.14 first-use rules only. Bind each offered interaction to its exact visit in this episode run. */
internal fun earnedFirstUses(
    episode: Int,
    rules: Map<String, Skill>,
    visits: Map<HelpStats.Visit, Interaction>,
    stats: HelpStats,
    already: Set<String>,
): Set<String> {
    if (episode < 1 || stats.episode != episode) return already.toSet()
    val offered = visits.toMap()
    val used = mutableSetOf<Skill>()
    for (visit in stats.questions().keys) {
        val interaction = offered[visit] ?: continue
        used.addAll(Skill.of(interaction))
    }
    return buildSet {
        addAll(already)
        for ((id, skill) in rules) if (skill in used) add(id)
    }
}
