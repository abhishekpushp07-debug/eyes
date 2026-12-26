package studio.apps.chat.media

import androidx.compose.runtime.Stable

private const val FIRST_PAGE = 0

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

/** The key belongs to the exact revealed VM item, including for loaded media in a release title. */
internal data class GridItem(
    val key: ArtworkKey,
    val assetId: String,
    val kind: GridKind,
    val label: String,
    val page: Int = FIRST_PAGE,
) {
    val sequence: Long get() = key.seq.toLong()
    val id = "$sequence:$page:$assetId"
}

@Stable
internal class MediaGrid(
    thread: String,
    items: Sequence<GridItem>,
    val unavailable: (String) -> Boolean = { false },
    private val isRevealed: (ArtworkKey) -> Boolean,
) {
    /** Stable sorting leaves pages of the same message in their authored order. */
    private val byTab =
        items
            .filter { it.key.thread.value == thread && isRevealed(it.key) }
            .sortedByDescending { it.sequence }
            .groupBy { it.kind.tab }

    fun entries(tab: MediaTab): List<GridItem> = byTab[tab].orEmpty().filter { isRevealed(it.key) }

    fun open(
        item: GridItem,
        display: (GridItem) -> Unit,
    ): Boolean {
        if (!visible(item)) return false
        display(item)
        return true
    }

    private fun visible(item: GridItem): Boolean =
        isRevealed(item.key) && byTab[item.kind.tab].orEmpty().any { it === item }

    fun showInChat(
        item: GridItem,
        navigate: (Long) -> Unit,
    ) {
        if (visible(item)) navigate(item.sequence)
    }
}
