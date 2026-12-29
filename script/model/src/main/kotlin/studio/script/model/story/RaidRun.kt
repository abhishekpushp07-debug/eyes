package studio.script.model.story

import studio.script.model.story.FieldRun.Event
import studio.script.model.story.FieldRun.Step

/** All units go out together, so the order of the moves decides nothing. A unit sent to two doors is no order. */
internal fun FieldBrief.Raid.play(
    truth: FieldTruth.Raid,
    order: Order,
): FieldRun? {
    val sent = order.moves.associate { it.what to it.at }
    val known = units.map { it.id }.containsAll(sent.keys) && doors.keys.containsAll(sent.values)
    if (!known || sent.size < order.moves.size) return null
    val posts = units.mapNotNull { unit -> sent[unit.id]?.let { Guard(unit, it, unit.walk[it]) } }
    val runs = truth.runners.map { it.run(posts) }
    val opened = runs.flatMap { it.steps }.filter { it.event == Event.OPEN }
    val steps = posts.flatMap { it.steps(opened) } + runs.flatMap { it.steps }
    return FieldRun(runs.map { it.degree }.fold(Degree.CLEAN, Degree::and), steps.sortedBy { it.minute })
}

/** [arrives] is null when the door is out of reach. */
private data class Guard(
    val unit: FieldBrief.Unit,
    val door: String,
    val arrives: Int?,
) {
    fun steps(opened: List<Step>): List<Step> =
        buildList {
            add(step(START, Event.LEFT))
            if (arrives == null) return@buildList
            add(step(arrives, Event.REACHED))
            if (opened.any { it.at == door && it.minute < arrives }) add(step(arrives, Event.GONE))
        }

    fun step(
        minute: Int,
        event: Event,
    ) = Step(minute, event, unit.id, door, unit.id)
}

/** One door a minute, the first in the minute he leaves. */
private fun FieldTruth.Runner.run(posts: List<Guard>): FieldRun {
    val steps = mutableListOf<Step>()
    for ((index, door) in doors.withIndex()) {
        val now = minute + index
        val there = posts.filter { it.door == door && it.arrives != null && it.arrives <= now }
        if (there.isEmpty()) {
            steps += Step(now, Event.OPEN, name, door)
            continue
        }
        steps += Step(now, Event.HELD, name, door, there.first().unit.id)
        if (there.sumOf { it.unit.strength } >= strength) return FieldRun(Degree.CLEAN, steps)
        return FieldRun(Degree.COSTLY, steps + there.first().step(now, Event.HURT))
    }
    return FieldRun(if (matters) Degree.LOST else Degree.COSTLY, steps)
}

private const val START = 0
