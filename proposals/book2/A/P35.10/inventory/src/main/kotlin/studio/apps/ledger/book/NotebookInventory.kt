package studio.apps.ledger.book

/** One writer owns selection, inventory changes and the child operation across shell replacements. */
internal class NotebookInventory {
    class Selection internal constructor()
    class Child internal constructor()

    private val host = NotebookHost()
    private var scanning: Selection? = null
    private var selected: Selection? = null
    private var pending: Child? = null
    private var ended = false
    private var checking = false

    fun withdraw() {
        host.withdraw()
        selected = null
        scanning = null
    }

    /** Read the full authoritative inventory now, including retained history. Even equal reads are new visits. */
    fun select(verified: () -> Boolean): Selection? {
        if (pending != null) return null
        withdraw()
        val next = Selection()
        scanning = next
        if (!verified() || scanning !== next) return null
        scanning = null
        selected = next
        return next
    }

    fun current(selection: Selection): Boolean = selected === selection

    fun visit(selection: Selection): NotebookHost.Visit? = if (current(selection)) host.begin() else null

    /** Reserve before dispatch. Keep the issued child with the original request through stop and cleanup. */
    fun reserve(selection: Selection): Child? {
        if (!current(selection)) return null
        withdraw()
        return Child().also { pending = it }
    }

    fun terminal(child: Child): Boolean {
        if (child !== pending || ended) return false
        ended = true
        return true
    }

    /** The exact child's rescan may be inconclusive. Success only permits another selection. */
    fun acknowledge(child: Child, confirmed: () -> Boolean): Boolean {
        if (child !== pending || !ended || checking) return false
        checking = true
        try {
            if (!confirmed()) return false
        } finally {
            checking = false
        }
        pending = null
        ended = false
        return true
    }
}
