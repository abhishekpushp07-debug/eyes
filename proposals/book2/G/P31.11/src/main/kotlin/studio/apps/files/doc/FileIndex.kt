package studio.apps.files.doc

/** Use supplied serials verbatim. Only a visible destination creates a navigation action. */
internal class FileIndex(
    pages: StubPages,
    entries: List<Entry>,
    openPage: (Int) -> Boolean,
) {
    data class Entry(val serial: String, val description: String, val page: Int? = null)
    class Row(val serial: String, val description: String, val onClick: (() -> Boolean)?)

    private var navigate: ((Int) -> Boolean)? = openPage

    val rows = buildList {
        for (entry in entries) {
            val page = entry.page
            val action = if (page != null && pages.canOpen(page)) {
                { navigate?.invoke(page) == true }
            } else null
            add(Row(entry.serial, entry.description, action))
        }
    }

    fun close() {
        navigate = null
    }
}
