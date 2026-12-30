package studio.sim

import studio.kernel.SourceRef

/** One line, how long somebody typed it and how long it was there to be read. Or, without [seq], a hand. */
internal data class Wait(
    val what: String,
    val seq: Int? = null,
    val op: Int? = null,
    val typed: Long = 0,
    val stood: Long = 0,
) {
    val ms: Long get() = typed + stood

    fun report(lines: List<SourceRef>): String {
        val place = op?.let(lines::getOrNull)?.let { "${it.file.substringAfterLast('/')}:${it.line}  " }.orEmpty()
        return "${ms.seconds()} s, typed ${typed.seconds()}, stood ${stood.seconds()}  $place$what"
    }
}

/** Everything that stood between him and a question. */
internal data class Way(
    val waits: List<Wait>,
) {
    val ms: Long = waits.sumOf { it.ms }

    /** The lines to look at first when the way is too long. A writer cannot shorten a hand. */
    val dearest: List<Wait> get() = waits.filter { it.seq != null }.sortedByDescending { it.ms }.take(NAMED)

    private companion object {
        const val NAMED = 5
    }
}

/** An episode from its first second to its end: a way to every question, and what comes after the last. */
internal data class EpisodeWays(
    val asked: List<Way>,
    val rest: Way,
) {
    val first: Way? get() = asked.firstOrNull()
    val quiet: Way get() = (asked + rest).maxBy { it.ms }
    val ms: Long get() = (asked + rest).sumOf { it.ms }
}

internal fun Long.seconds() = "${this / SECOND}.${this % SECOND / TENTH}"

private const val SECOND = 1000
private const val TENTH = 100
