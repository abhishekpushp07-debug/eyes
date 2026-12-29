package studio.script.cli

import studio.script.compiler.hint.AnswerShape
import studio.script.compiler.hint.HintWarning
import studio.script.compiler.hint.shapeHints
import studio.script.compiler.report.Question
import studio.script.compiler.report.Site
import studio.script.compiler.report.skillTable
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind

internal data class HeldTarget(val id: Int, val form: Form, val seen: Boolean, val indexed: Boolean = false)

internal data class GuidanceEvidence(
    val options: List<AnswerShape>,
    val rightIndex: Int?,
    val writtenHints: Int,
    val held: List<HeldTarget>,
    val lastSteps: Int,
    val visits: Int
)

/** Read-only projection for studioc doctor --guidance. No option text, target IDs or place names are emitted. */
internal fun doctorGuidance(
    episodes: Int,
    roads: List<List<Question>>,
    prerequisites: Map<Skill, Set<Skill>>,
    evidence: Map<Site, GuidanceEvidence>
): String {
    val table = skillTable(episodes, roads, prerequisites)
    val questions = roads.flatten().associateBy { it.site }.toSortedMap()
    require(questions.keys == evidence.keys) { "Guidance sites differ from compiled questions" }
    val missing = mutableListOf<Site>()
    val dropped = mutableListOf<Site>()
    val unvisited = mutableListOf<Site>()
    data class Rank(val site: Site, val primary: Skill, val size: Int, val last: Int, val visits: Int) {
        val numerator = (size.toLong() * last).toBigInteger()
    }
    val rows = mutableListOf<Rank>()
    for ((site, q) in questions) {
        val data = evidence.getValue(site)
        val interaction = q.interaction
        require(data.lastSteps in 0..data.visits && data.writtenHints >= 0) { "Invalid counts at $site" }
        require(Interaction(interaction.kind, data.options, interaction.staging) == interaction) { "Stale forms at $site" }
        val plan = shapeHints(interaction.kind, data.options, data.rightIndex, interaction.staging)
        if (plan.hint == null) {
            require(data.lastSteps == 0) { "Decision has a ladder at $site" }
            continue
        }
        if (data.writtenHints == 0) missing += site
        if (plan.warning == HintWarning.HINT_PLACE_TOO_NARROW) dropped += site
        val form = data.options[requireNotNull(data.rightIndex)].form
        if (form == Form.Written || form == Form.Nothing) continue
        if (data.visits == 0) {
            unvisited += site
            continue
        }
        val held = mutableMapOf<Int, HeldTarget>()
        for (target in data.held) {
            if (target.form != form) continue
            require(held.getOrPut(target.id) { target } == target) { "Conflicting target visibility at $site" }
        }
        val size = held.values.count { it.seen && (interaction.kind != Kind.Search || it.indexed) }
        rows += Rank(site, plan.primary, size, data.lastSteps, data.visits)
    }
    return buildString {
        appendLine("Site | Primary skill | Haystack | Last step / visits")
        val ranked = rows.sortedWith { a, b ->
            val left = b.numerator * a.visits.toBigInteger()
            val right = a.numerator * b.visits.toBigInteger()
            if (left == right) a.site.compareTo(b.site) else left.compareTo(right)
        }
        for (row in ranked.take(20)) {
            appendLine("${row.site} | ${row.primary} | ${row.size} | ${row.last}/${row.visits}")
        }
        appendLine("No written hint | ${missing.joinToString()}")
        appendLine("HINT_PLACE_TOO_NARROW | ${dropped.joinToString()}")
        appendLine("Unvisited | ${unvisited.joinToString()}")
        for (w in table.warnings) {
            val prerequisite = w.buildsOn?.let { " requires $it" }.orEmpty()
            appendLine("${w.code} | ${w.site} | ${w.skill}$prerequisite")
        }
    }
}
