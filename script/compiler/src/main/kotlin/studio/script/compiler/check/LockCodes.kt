package studio.script.compiler.check

import studio.script.model.story.LockPad

private const val FOR_EVERY_GUESS = 5L
private const val ONE = 1L
private const val NONE = 0L
private const val FIRST = 0

/** How many codes fit what the glass shows. That is what a player without a clue has to try. */
internal fun LockPad.codes(): Long =
    when {
        kind == LockPad.Kind.PATTERN -> drawings(emptyList())
        marks.isEmpty() -> codes(kind.keys.toList(), length)
        else -> codes(marks.distinct(), length)
    }

/** A code that nobody reasoned out is luck. At most one in five may be tried before the time is over. */
internal fun LockPad.guesses(): Int = (codes() / FOR_EVERY_GUESS).toInt()

/** Each marked key is in the code, at least as often as fingers have marked it. */
private fun LockPad.codes(
    keys: List<Int>,
    places: Int,
): Long {
    val key = keys.firstOrNull() ?: return if (places == FIRST) ONE else NONE
    val least = marks.count { it == key }
    return (least..places).sumOf { times -> choose(places, times) * codes(keys - key, places - times) }
}

private fun choose(
    of: Int,
    take: Int,
): Long = (FIRST until take).fold(ONE) { ways, taken -> ways * (of - taken) / taken.inc() }

/** On clean glass a player cannot know how many dots it are, and with marks he knows them all. */
private fun LockPad.drawings(way: List<Int>): Long {
    val full = if (marks.isEmpty()) way.size >= LockPad.SHORTEST else way.size == marks.size
    val dots = if (marks.isEmpty()) kind.keys.toList() else marks
    val next =
        dots.filter { dot ->
            val crossed = way.lastOrNull()?.let { LockPad.between(it, dot) }
            dot !in way && (crossed == null || crossed in way)
        }
    return (if (full) ONE else NONE) + next.sumOf { drawings(way + it) }
}
