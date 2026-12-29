package studio.ui.phone.pick

/** Indices refer to the same immutable token list across line wraps and selection changes. */
public class WordPickerState(
    words: List<String>,
) {
    public val words: List<String> = buildList(words.size) { addAll(words) }
    /** Each valid edit creates a fresh range so a preview can identify the exact selection. */
    public var range: IntRange? = null
        private set

    private var anchor: Int? = null
    private var waitingForTap = false

    /** The first tap can be confirmed alone. A second tap finishes the run in either direction. */
    public fun tap(index: Int) {
        if (index !in words.indices) return
        val start = anchor
        if (waitingForTap && start != null) {
            select(start, index)
            anchor = null
            waitingForTap = false
        } else {
            select(index, index)
            anchor = index
            waitingForTap = true
        }
    }

    /** Start a new drag even if a previous first tap is still pending. */
    public fun beginDrag(index: Int) {
        if (index !in words.indices) return
        anchor = index
        waitingForTap = false
        select(index, index)
    }

    /** Keep the touched word fixed when the pointer crosses it and reverses direction. */
    public fun dragTo(index: Int) {
        if (index !in words.indices) return
        val start = anchor ?: index
        anchor = start
        waitingForTap = false
        select(start, index)
    }

    public fun selected(): String? =
        range?.let { words.subList(it.first, it.last.inc()).joinToString(" ") }

    private fun select(
        start: Int,
        end: Int,
    ) {
        range = IntRange(minOf(start, end), maxOf(start, end))
    }
}
