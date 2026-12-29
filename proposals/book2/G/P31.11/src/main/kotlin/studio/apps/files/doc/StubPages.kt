package studio.apps.files.doc

import studio.script.model.ir.Document

/** The closed stack follows the last shown page. It never supplies page, text or action nodes. */
internal class StubPages(
    document: Document,
    closedLabel: (count: Int) -> String,
    private val counterLabel: (current: Int, total: Int) -> String,
) {
    data class Stack(val count: Int, val label: String)

    val shown = buildList { addAll(document.pages) }
    val total = document.totalPages
    val stack = document.stubPages.takeIf { it > 0 }?.let { Stack(it, closedLabel(it)) }

    fun canOpen(page: Int): Boolean = page in 1..shown.size

    fun counter(page: Int): String? = if (canOpen(page)) counterLabel(page, total) else null
}
