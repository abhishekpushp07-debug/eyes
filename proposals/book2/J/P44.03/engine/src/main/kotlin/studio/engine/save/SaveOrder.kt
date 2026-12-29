package studio.engine.save

import studio.kernel.TitleId

public enum class Order { Same, Ancestor, Descendant, Diverged }

/** Projection of a verified checkpoint. A missing completed journal means lost evidence. */
internal class History<I : Any, R : Any>(
    val title: TitleId,
    val lineage: Lineage,
    episodeKeys: List<String>,
    completed: List<R>,
    retained: List<List<I>?>,
    active: List<I>?,
) {
    val keys = episodeKeys.toList()
    val results = completed.toList()
    val journals = retained.map { it?.toList() }
    val current = active?.toList()
    val complete = (results.isNotEmpty() || current != null) &&
        keys.size == results.size + (if (current == null) 0 else 1) && keys.none { it.isBlank() } &&
        results.size == journals.size && journals.none { it == null }
}

internal object SaveOrder {
    /** Null leaves the decision pending. Use immutable input and result elements with structural equality. */
    fun <I : Any, R : Any> compare(a: History<I, R>, b: History<I, R>): Order? {
        if (!a.complete || !b.complete || a.title != b.title) return null
        for (i in 0 until minOf(a.keys.size, b.keys.size)) if (a.keys[i] != b.keys[i]) return null
        if (a.lineage.origin != b.lineage.origin) return Order.Diverged
        val common = minOf(a.results.size, b.results.size)
        for (i in 0 until common) {
            if (a.results[i] != b.results[i] || a.journals[i] != b.journals[i]) return Order.Diverged
        }
        if (a.results.size < b.results.size) {
            return if (prefix(a.current, b.journals[common])) Order.Ancestor else Order.Diverged
        }
        if (b.results.size < a.results.size) {
            return if (prefix(b.current, a.journals[common])) Order.Descendant else Order.Diverged
        }
        return when {
            a.current == b.current -> Order.Same
            prefix(a.current, b.current) -> Order.Ancestor
            prefix(b.current, a.current) -> Order.Descendant
            else -> Order.Diverged
        }
    }

    private fun <I> prefix(before: List<I>?, after: List<I>?): Boolean =
        before == null || (after != null && before.size <= after.size && before == after.subList(0, before.size))
}
