package studio.surfaces.search

import java.util.Collections

/** The ticket distinguishes repeated requests for identical text while older work is in flight. */
internal class SearchRequest<F>(
    val text: String,
    val filters: F,
    val readyAtMs: Long,
)

internal class SearchState<F, R>(
    private val maxRecent: Int,
) {
    private var pending: SearchRequest<F>? = null
    private var running: SearchRequest<F>? = null

    var results: List<R> = emptyList()
        private set

    var recent: List<String> = emptyList()
        private set

    fun change(
        text: String,
        filters: F,
        nowMs: Long,
        timeOnly: Boolean = false,
    ) {
        running = null
        pending = null
        if (text.isBlank() && !timeOnly) {
            results = emptyList()
        } else {
            pending = SearchRequest(text, filters, nowMs + DEBOUNCE_MS)
        }
    }

    fun takeDue(nowMs: Long): SearchRequest<F>? {
        val request = pending ?: return null
        if (request.readyAtMs > nowMs) return null
        pending = null
        running = request
        return request
    }

    fun complete(
        request: SearchRequest<F>,
        rows: List<R>,
    ): Boolean {
        if (running !== request) return false
        // A deferred list may observe a slot change while its contents are being materialized.
        val snapshot = rows.toList()
        if (running !== request) return false
        results = Collections.unmodifiableList(snapshot)
        running = null
        val text = request.text
        if (text.isNotBlank()) {
            recent =
                Collections.unmodifiableList(
                    (listOf(text) + recent.filterNot { it == text }).take(maxRecent.coerceAtLeast(NONE)),
                )
        }
        return true
    }

    /** Switches of story, save slot or branch must also invalidate delayed and in-flight results. */
    fun clear() {
        running = null
        pending = null
        recent = emptyList()
        results = emptyList()
    }

    companion object {
        private const val NONE = 0
        const val DEBOUNCE_MS = 80L
    }
}
