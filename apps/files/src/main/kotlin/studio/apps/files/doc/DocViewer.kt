package studio.apps.files.doc

/** Treat a page break as layout. It must never consume a line number in a binding. */
internal class DocViewer<F>(
    private val file: F,
    pages: List<List<String>>,
) {
    private val lines = pages.flatten()
    private val starts = pages.runningFold(ORIGIN) { total, page -> total + page.size }
    var selected: Int? = null
        private set

    fun select(
        page: Int,
        line: Int,
    ): Boolean {
        selected = null
        val first = starts.getOrNull(page.dec()) ?: return false
        val next = starts.getOrNull(page) ?: return false
        if (line !in FIRST..(next - first)) return false
        selected = first + line
        return true
    }

    fun <T> answer(
        lineTarget: ((F, Int) -> T)?,
        textTarget: ((String) -> T)?,
    ): T? {
        val number = selected ?: return null
        return lineTarget?.invoke(file, number) ?: textTarget?.invoke(lines[number.dec()])
    }

    private companion object {
        const val ORIGIN = 0
        const val FIRST = 1
    }
}
