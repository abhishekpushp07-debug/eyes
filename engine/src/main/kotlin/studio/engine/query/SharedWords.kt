package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.Fold

/** The same words stand at [here] in one sentence and at [there] in the other, cut at whole words. */
public data class SharedWords(
    val here: IntRange,
    val there: IntRange,
)

/**
 * What two sentences have in common, longest run first, wherever the runs stand: people keep the words and turn the
 * sentence round. A single short word is no trace of anybody.
 */
internal fun sharedWords(
    here: String,
    there: String,
): PersistentList<SharedWords> {
    val left = words(here).toMutableList<Word?>()
    val right = words(there).toMutableList<Word?>()
    val shared = mutableListOf<SharedWords>()
    while (true) {
        val run = longestRun(left, right) ?: return shared.toPersistentList()
        shared += SharedWords(left.take(run.left, run.size), right.take(run.right, run.size))
    }
}

private const val TELLING_LETTERS = 4
private const val ALONE = 1
private val spaces = Regex("""\S+""")

private class Word(
    val key: String,
    val at: IntRange,
) {
    val telling get() = key.length >= TELLING_LETTERS || key.any(Char::isDigit)
}

private class Run(
    val left: Int,
    val right: Int,
    val size: Int,
    val words: String,
)

/** Everything that hangs together between two spaces is lit as one, with its comma. */
private fun words(text: String): List<Word> =
    spaces.findAll(text).toList().flatMap { part -> Fold.tokens(part.value).map { Word(it, part.range) } }

/** Equal runs are told apart by their place and then by their words, so that both directions choose the same one. */
private val better = compareByDescending<Run> { it.size }.thenBy { it.left + it.right }.thenBy { it.words }

private fun longestRun(
    left: List<Word?>,
    right: List<Word?>,
): Run? =
    left.indices
        .asSequence()
        .flatMap { from -> right.indices.asSequence().mapNotNull { runAt(left, from, right, it) } }
        .minWithOrNull(better)

private fun runAt(
    left: List<Word?>,
    from: Int,
    right: List<Word?>,
    to: Int,
): Run? {
    val same =
        left.drop(from).zip(right.drop(to)).takeWhile { (one, other) -> one != null && one.key == other?.key }
    val first = same.firstOrNull()?.first ?: return null
    if (same.size == ALONE && !first.telling) return null
    return Run(from, to, same.size, same.joinToString(" ") { it.first?.key.orEmpty() })
}

/** A word that belongs to a run belongs to no other. */
private fun MutableList<Word?>.take(
    from: Int,
    size: Int,
): IntRange {
    val run = subList(from, from + size)
    val range = run.filterNotNull().let { it.first().at.first..it.last().at.last }
    run.fill(null)
    return range
}
