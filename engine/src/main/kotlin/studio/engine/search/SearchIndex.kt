package studio.engine.search

import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.StoryInstant
import java.util.BitSet

internal enum class SearchField {
    MESSAGE,
    HISTORY,
    CAPTION,
    WRITER,
    TRANSCRIPT,
    PILL,
    NARRATION,
    DOCUMENT_LINE,
    FILE_NAME,
    INFO_ROW,
    PIN_TITLE,
    PIN_DESCRIPTION,
}

internal data class Location<C : Any>(
    val context: C,
    val seq: Long,
    val field: SearchField,
)

internal data class SearchEntry<C : Any>(
    val location: Location<C>,
    val at: StoryInstant?,
    val sender: ContactId? = null,
)

/**
 * Append only fields emitted by the reveal projection. Each snapshot owns a path-copied AVL
 * dictionary and shares the old postings. There is no global string pool or title-wide cache.
 */
internal class SearchIndex<C : Any> private constructor(
    private val root: Terms<C>?,
    private val newest: IndexedField<C>?,
    private val history: Lazy<SearchIndex<C>>? = null,
) {
    val localCount: Int get() = newest?.number?.inc() ?: EMPTY_SIZE

    fun plus(
        entry: SearchEntry<C>,
        text: String,
    ): SearchIndex<C> {
        val tokens = Fold.tokens(text)
        // A captionless item still belongs to a chronological stream.
        if (tokens.isEmpty() && entry.at == null) return this
        val words = Array(tokens.size) { index -> root.find(tokens[index])?.key ?: tokens[index] }
        val item = IndexedField(entry, words, newest)
        var tree = root
        words.forEach { key -> tree = tree.insert(key, item) }
        return SearchIndex(tree, item, history)
    }

    /** Capture an immutable, disjoint set of finished episodes. Appends share the lazy archive. */
    fun withHistory(revealed: () -> Sequence<Pair<SearchEntry<C>, String>>): SearchIndex<C> =
        SearchIndex(root, newest, lazy { rebuild(revealed()) })

    /** Each field is visited at most once even when several tokens share the same prefix. */
    fun candidates(
        token: String,
        prefix: Boolean,
        visit: (IndexedField<C>) -> Unit,
    ) {
        history?.value?.candidates(token, prefix, visit)
        when {
            token.isEmpty() -> {
                var row = newest
                while (row != null) {
                    visit(row)
                    row = row.previous
                }
            }

            prefix -> {
                val seen = BitSet()
                root.startsWith(token) { row ->
                    if (!seen[row.number]) {
                        seen.set(row.number)
                        visit(row)
                    }
                }
            }

            else -> {
                root.find(token)?.forEach(visit)
            }
        }
    }

    fun countBetween(
        from: StoryInstant,
        to: StoryInstant,
    ): Int {
        var count = history?.value?.countBetween(from, to) ?: EMPTY_SIZE
        var row = newest
        while (row != null) {
            val at = row.entry.at
            if (at != null && at >= from && at <= to) count++
            row = row.previous
        }
        return count
    }

    companion object {
        fun <C : Any> empty(): SearchIndex<C> = SearchIndex(null, null)

        fun <C : Any> rebuild(revealed: Sequence<Pair<SearchEntry<C>, String>>): SearchIndex<C> =
            revealed.fold(empty<C>()) { index, (entry, text) -> index.plus(entry, text) }
    }
}

private const val EMPTY_SIZE = 0
private const val MAX_HEIGHT_DIFFERENCE = 1

internal class IndexedField<C : Any>(
    val entry: SearchEntry<C>,
    private val words: Array<String>,
    internal val previous: IndexedField<C>?,
) {
    val number: Int = previous?.number?.inc() ?: EMPTY_SIZE
    val indices: IntRange get() = words.indices

    operator fun get(index: Int): String = words[index]
}

private class Posting<C : Any>(
    val item: IndexedField<C>,
    val next: Posting<C>?,
)

private class Terms<C : Any>(
    val key: String,
    val postings: Posting<C>,
    val left: Terms<C>? = null,
    val right: Terms<C>? = null,
) {
    val height: Int = maxOf(left.depth(), right.depth()).inc()

    fun forEach(visit: (IndexedField<C>) -> Unit) {
        var node: Posting<C>? = postings
        while (node != null) {
            visit(node.item)
            node = node.next
        }
    }

    fun balance(): Terms<C> {
        if (left != null && left.height - right.depth() > MAX_HEIGHT_DIFFERENCE) {
            val branch = if (left.right.depth() > left.left.depth()) left.rotateLeft() else left
            return Terms(key, postings, branch, right).rotateRight()
        }
        if (right != null && right.height - left.depth() > MAX_HEIGHT_DIFFERENCE) {
            val branch = if (right.left.depth() > right.right.depth()) right.rotateRight() else right
            return Terms(key, postings, left, branch).rotateLeft()
        }
        return this
    }

    private fun rotateLeft(): Terms<C> {
        val pivot = checkNotNull(right)
        return Terms(pivot.key, pivot.postings, Terms(key, postings, left, pivot.left), pivot.right)
    }

    private fun rotateRight(): Terms<C> {
        val pivot = checkNotNull(left)
        return Terms(pivot.key, pivot.postings, pivot.left, Terms(key, postings, pivot.right, right))
    }
}

private fun <C : Any> Terms<C>?.depth(): Int = this?.height ?: EMPTY_SIZE

private fun <C : Any> Terms<C>?.insert(
    word: String,
    item: IndexedField<C>,
): Terms<C> =
    when {
        this == null -> Terms(word, Posting(item, null))
        word < key -> Terms(key, postings, left.insert(word, item), right).balance()
        word > key -> Terms(key, postings, left, right.insert(word, item)).balance()
        postings.item === item -> this
        else -> Terms(key, Posting(item, postings), left, right)
    }

private tailrec fun <C : Any> Terms<C>?.find(word: String): Terms<C>? =
    when {
        this == null -> null
        word < key -> left.find(word)
        word > key -> right.find(word)
        else -> this
    }

private fun <C : Any> Terms<C>?.startsWith(
    prefix: String,
    visit: (IndexedField<C>) -> Unit,
) {
    if (this == null) return
    val match = key.startsWith(prefix)
    if (key > prefix) left.startsWith(prefix, visit)
    if (match) forEach(visit)
    if (key < prefix || match) right.startsWith(prefix, visit)
}
