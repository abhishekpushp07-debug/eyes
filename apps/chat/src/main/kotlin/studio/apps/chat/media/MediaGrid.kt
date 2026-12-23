package studio.apps.chat.media

internal enum class MediaTab { IMAGES, VOICE, DOCUMENTS }

internal enum class GridKind(
    val tab: MediaTab,
) {
    PHOTO(MediaTab.IMAGES),
    SCAN(MediaTab.IMAGES),
    SCREENSHOT(MediaTab.IMAGES),
    VOICE(MediaTab.VOICE),
    DOCUMENT(MediaTab.DOCUMENTS),
}

internal data class GridItem(
    val thread: String,
    val sequence: Long,
    val assetId: String,
    val kind: GridKind,
    val label: String,
)

internal class MediaGrid(
    thread: String,
    items: Sequence<GridItem>,
    private val isRevealed: (Long) -> Boolean,
) {
    /** Stable sorting leaves pages of the same message in their authored order. */
    private val byTab =
        items
            .filter { it.thread == thread && isRevealed(it.sequence) }
            .sortedByDescending { it.sequence }
            .groupBy { it.kind.tab }

    fun entries(tab: MediaTab): List<GridItem> = byTab[tab].orEmpty().filter { isRevealed(it.sequence) }

    fun open(
        item: GridItem,
        display: (GridItem) -> Unit,
    ) {
        if (visible(item)) display(item)
    }

    private fun visible(item: GridItem): Boolean = isRevealed(item.sequence) && item in byTab[item.kind.tab].orEmpty()

    fun showInChat(
        item: GridItem,
        navigate: (Long) -> Unit,
    ) {
        if (visible(item)) navigate(item.sequence)
    }
}
