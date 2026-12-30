package studio.script.model.story

import studio.kernel.Fold
import java.text.Normalizer

/** The same words stand at [here] in one sentence and at [there] in the other, cut at whole words. */
public data class SharedWords(
    val here: IntRange,
    val there: IntRange,
)

/**
 * What two sentences have in common, longest run first, wherever the runs stand: people keep the words and turn the
 * sentence round. A single short word is no trace of anybody.
 */
public fun sharedWords(
    here: String,
    there: String,
): List<SharedWords> {
    val left = words(here).toMutableList<Word?>()
    val right = words(there).toMutableList<Word?>()
    val shared = mutableListOf<SharedWords>()
    while (true) {
        val run = longestRun(left, right) ?: return shared.toList()
        shared += SharedWords(left.take(run.left, run.size), right.take(run.right, run.size))
    }
}

/** The words of a sentence as [sharedWords] compares them: without capitals and commas, but with every vowel sign. */
public fun wordsOf(text: String): List<String> = words(text).map { it.key }

private const val TELLING_LETTERS = 4
private const val ALONE = 1
private const val FIRST = 0

/** What hangs together between two spaces. A coin belongs to its sum, with a space or without. */
private val parts = Regex("""\p{Sc}\s+\d\S*|\S+""")

/** What a search may pass over and a comparison may not: पिता is not पति, and ₹500 is not $500. */
private val signs = Regex("""[\p{M}\p{Sc}]""")

private val coin = Regex("""(\p{Sc})\s+""")

/** They only say how what stands beside them is drawn. */
private val drawing = Regex("""[\uFE00-\uFE0F\u20E3\u200C\u200D]""")

/** A sign rides through the folding as a letter that no language of ours has, and so keeps its place in the word. */
private const val SIGNS = 0x20000

private class Word(
    val key: String,
    private val letters: Int,
    val at: IntRange,
) {
    val telling get() = letters >= TELLING_LETTERS || key.any(Char::isDigit)
}

private class Run(
    val left: Int,
    val right: Int,
    val size: Int,
    val words: String,
)

/** Everything that hangs together between two spaces is lit as one, with its comma. */
private fun words(text: String): List<Word> =
    parts.findAll(text).toList().flatMap { part ->
        val plain = Normalizer.normalize(part.value.replace(drawing, ""), Normalizer.Form.NFKD).replace(coin, "$1")
        val spelled = signs.replace(plain) { Character.toString(SIGNS + it.value.codePointAt(FIRST)) }
        Fold.tokens(spelled).map { word -> Word(word, word.count { !it.isSurrogate() }, part.range) }
    }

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
