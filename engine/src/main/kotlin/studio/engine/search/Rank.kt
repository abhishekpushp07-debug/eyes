package studio.engine.search

import java.util.BitSet

internal enum class Rank { PHRASE, WHOLE, PREFIX }

internal data class RankedHit<C : Any>(
    val rank: Rank,
    val hit: Hit<C>,
)

internal fun <C : Any> IndexedField<C>.rank(terms: SearchTerms): RankedHit<C>? {
    val words = terms.words
    if (words.size == SINGLE_WORD) return rankWord(words.first(), terms.prefix)
    if (words.isEmpty()) return RankedHit(Rank.WHOLE, Hit(entry, emptyList()))
    val offsets = BitSet()
    for (phrase in terms.phrases) {
        if (!matchPhrase(words, phrase, offsets)) return null
    }
    val rank = matchUnquoted(terms, offsets) ?: return null
    return RankedHit(rank, Hit(entry, indices.filter { offsets[it] }))
}

private fun <C : Any> IndexedField<C>.matchUnquoted(
    terms: SearchTerms,
    offsets: BitSet,
): Rank? {
    val words = terms.words
    var whole = true
    for (position in words.indices) {
        if (terms.phrases.any { position in it }) continue
        val prefix = terms.prefix && position == words.lastIndex
        val match = matchWord(words[position], prefix, offsets) ?: return null
        if (match == Rank.PREFIX) whole = false
    }
    return when {
        !whole -> Rank.PREFIX
        matchPhrase(words, words.indices, offsets) -> Rank.PHRASE
        else -> Rank.WHOLE
    }
}

private fun <C : Any> IndexedField<C>.matchWord(
    word: String,
    allowPrefix: Boolean,
    offsets: BitSet,
): Rank? {
    var found: Rank? = null
    for (at in indices) {
        if (this[at] == word) {
            found = Rank.WHOLE
            offsets.set(at)
        } else if (allowPrefix && this[at].startsWith(word)) {
            if (found == null) found = Rank.PREFIX
            offsets.set(at)
        }
    }
    return found
}

private fun <C : Any> IndexedField<C>.matchPhrase(
    words: List<String>,
    phrase: IntRange,
    offsets: BitSet,
): Boolean {
    val width = (phrase.last - phrase.first).inc()
    var found = false
    for (at in indices) {
        if (at + width > indices.last.inc()) break
        if (phrase.all { this[at + (it - phrase.first)] == words[it] }) {
            offsets.set(at, at + width)
            found = true
        }
    }
    return found
}

private fun <C : Any> IndexedField<C>.rankWord(
    word: String,
    prefix: Boolean,
): RankedHit<C>? {
    if (prefix && word.length == SINGLE_WORD && indices.last < Long.SIZE_BITS) {
        return rankInitial(word.first())
    }
    val offsets = ArrayList<Int>()
    var rank = Rank.PREFIX
    for (at in indices) {
        val token = this[at]
        if (token == word) {
            rank = Rank.PHRASE
            offsets.add(at)
        } else if (prefix && token.startsWith(word)) {
            offsets.add(at)
        }
    }
    return if (offsets.isEmpty()) null else RankedHit(rank, Hit(entry, offsets))
}

/** Most rows fit in one machine word. Capture every offset in one pass without boxing each index. */
private fun <C : Any> IndexedField<C>.rankInitial(initial: Char): RankedHit<C>? {
    var bits = EMPTY_BITS
    var rank = Rank.PREFIX
    for (at in indices) {
        val token = this[at]
        if (token.first() == initial) {
            bits = bits or (LOW_BIT shl at)
            if (token.length == SINGLE_WORD) rank = Rank.PHRASE
        }
    }
    return if (bits == EMPTY_BITS) null else RankedHit(rank, Hit(entry, OffsetBits(bits)))
}

private class OffsetBits(
    private val bits: Long,
) : AbstractList<Int>() {
    override val size: Int get() = bits.countOneBits()

    override fun get(index: Int): Int {
        if (index !in indices) throw IndexOutOfBoundsException()
        var remaining = bits
        repeat(index) { remaining = remaining and remaining.dec() }
        return remaining.countTrailingZeroBits()
    }
}

private const val EMPTY_BITS = 0L
private const val LOW_BIT = 1L
private const val SINGLE_WORD = 1
