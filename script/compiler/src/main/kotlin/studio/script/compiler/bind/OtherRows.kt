package studio.script.compiler.bind

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.story.EndingTable.Row
import studio.script.model.story.EndingTable.Settled

private const val YES = 1
private const val NO = 0

/** What a row asks about, with the answer to it: yes or no for a flag, the number of the option for a question. */
private sealed interface Reads {
    data class Flag(
        val id: FlagId,
    ) : Reads

    data class Question(
        val episode: Int,
        val number: Int,
    ) : Reads
}

private typealias Facts = Map<Reads, Int>

/**
 * Everything that none of these rows takes, written out in rows that never overlap, so that the pack knows no exception.
 * [answers] says how many answers a question has. One fact after the other is decided until a row holds or none can.
 */
internal fun List<Row>.others(answers: (Settled) -> Int): Sequence<Row> {
    val choices = flatMap { it.chose }.associate { Reads.Question(it.episode, it.interaction) to answers(it) }
    return rest(map(Row::facts), emptyMap()) { choices[it] ?: YES.inc() }.map(Facts::row)
}

private fun rest(
    rows: List<Facts>,
    known: Facts,
    count: (Reads) -> Int,
): Sequence<Facts> =
    sequence {
        if (rows.any { it.isEmpty() }) return@sequence
        val next = rows.minByOrNull { it.size }?.keys?.first()
        if (next == null) {
            yield(known)
            return@sequence
        }
        for (answer in NO until count(next)) {
            val left = rows.filter { (it[next] ?: answer) == answer }.map { it - next }
            yieldAll(rest(left, known + (next to answer), count))
        }
    }

private fun Row.facts(): Facts =
    flags?.terms.orEmpty().associate { Reads.Flag(it.flag) to if (it.negated) NO else YES } +
        chose.associate { Reads.Question(it.episode, it.interaction) to it.option }

private fun Facts.row(): Row {
    val terms = entries.mapNotNull { (of, value) -> (of as? Reads.Flag)?.let { FlagExpr.Term(it.id, value == NO) } }
    val chose =
        entries.mapNotNull { (of, value) ->
            (of as? Reads.Question)?.let { Settled(it.episode, it.number, value) }
        }
    return Row(terms.takeIf { it.isNotEmpty() }?.let(::FlagExpr), chose)
}
