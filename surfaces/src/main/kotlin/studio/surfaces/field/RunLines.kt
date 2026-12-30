package studio.surfaces.field

import studio.kernel.Lexicon
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldRun
import studio.script.model.story.FieldRun.Event
import studio.script.model.words.P65Words

/** What happened, in the few words that find room on the plan. Null for what only a walk or a watch has. */
internal fun Lexicon.event(
    step: FieldRun.Step,
    brief: FieldBrief.Raid,
): String? {
    val key =
        when (step.event) {
            Event.LEFT -> P65Words.LEAVES
            Event.REACHED -> P65Words.THERE
            Event.OPEN -> P65Words.OPENED
            Event.GONE -> P65Words.LATE
            Event.HELD -> P65Words.HELD
            Event.HURT -> P65Words.HURT
            else -> return null
        }
    val sign = brief.units.firstOrNull { it.id == step.unit }?.sign
    return text(key, "name" to sign.orEmpty())
}

/**
 * One minute, a line for each step. Whoever comes too late is not reported twice, and one man who has gone through a
 * door in the [past] is no second one at the next.
 */
internal fun Lexicon.minute(
    steps: List<FieldRun.Step>,
    brief: FieldBrief.Raid,
    past: List<FieldRun.Step>,
): String {
    val late = steps.filter { it.event == Event.GONE }.map { it.unit }
    val out = past.filter { it.event == Event.OPEN }.map { it.who }
    return steps
        .filterNot { it.event == Event.REACHED && it.unit in late }
        .mapNotNull { line(it, brief, again = it.who in out) }
        .joinToString("\n")
}

/** With its door. On their way they have none yet. */
private fun Lexicon.line(
    step: FieldRun.Step,
    brief: FieldBrief.Raid,
    again: Boolean,
): String? {
    val out = if (again) P65Words.ON_HIS_WAY else P65Words.OUT
    val what = if (step.event == Event.OPEN) text(out) else event(step, brief)
    val door = brief.doors[step.at].takeIf { step.event != Event.LEFT }
    return if (what == null || door == null) what else text(P65Words.AT, "door" to door, "what" to what)
}
