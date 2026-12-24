package studio.surfaces.search

internal class SearchSurface<C>(
    private val jumpTo: (C, Long) -> Unit,
) {
    var minimized: Boolean = false
        private set

    fun open(
        context: C,
        seq: Long,
    ) {
        minimized = true
        jumpTo(context, seq)
    }

    fun restore() {
        minimized = false
    }
}
