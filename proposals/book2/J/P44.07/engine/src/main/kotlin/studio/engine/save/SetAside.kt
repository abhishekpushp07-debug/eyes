package studio.engine.save

import studio.engine.session.FileSpace

/** One private directory per title. Use only under the session's exclusive writer. */
internal class SetAside(private val files: FileSpace) {
    class Entry internal constructor(val dateMs: Long, internal val number: Long) {
        internal val name = "aside-$dateMs-$number.save"
    }

    private var rows = emptyList<Entry>()
    private var busy = false
    private var uncertain = false

    fun list(now: Long): List<Entry> = transaction {
        rows = scan(now)
        rows.toList()
    }

    /** Retain a verified outgoing save before allowing its replacement. */
    fun retain(now: Long, local: ByteArray) = transaction {
        val old = scan(now)
        store(now, local, old)
        if (old.size == 3) files.delete(old.last().name)
        Unit
    }

    /** The writer must verify the selected bytes and commit the local swap or throw. */
    fun restore(
        now: Long,
        selected: Entry,
        local: ByteArray,
        currentTitlePage: () -> Boolean,
        verify: (ByteArray) -> Boolean,
        install: (ByteArray) -> Unit,
    ): Boolean = transaction {
        if (rows.none { it === selected } || !currentTitlePage()) return@transaction false
        rows = emptyList()
        val old = scan(now)
        if (old.none { it.name == selected.name }) return@transaction false
        val bytes = files.read(selected.name)?.copyOf() ?: return@transaction false
        if (bytes.isEmpty() || !verify(bytes.copyOf()) || !currentTitlePage()) return@transaction false
        val retained = store(now, local, old)
        if (!currentTitlePage()) {
            files.delete(retained.name)
            return@transaction false
        }
        install(bytes)
        files.delete(selected.name)
        scan(now)
        true
    }

    private fun store(now: Long, local: ByteArray, old: List<Entry>): Entry {
        require(local.isNotEmpty())
        rows = emptyList()
        val next = Entry(now, Math.incrementExact(old.maxOfOrNull { it.number } ?: 0L))
        AtomicFile(files, next.name, "aside.bak", "aside.tmp").replace(local.copyOf(), rotate = false)
        return next
    }

    private fun scan(now: Long): List<Entry> {
        require(now >= 0)
        val pattern = Regex("""aside-([0-9]+)-([0-9]+)\.save""")
        val sorted = files.list().mapNotNull { name ->
            val match = pattern.matchEntire(name) ?: return@mapNotNull null
            val row = Entry(match.groupValues[1].toLong(), match.groupValues[2].toLong())
            check(row.name == name && row.dateMs <= now)
            row
        }.sortedByDescending { it.number }
        check(sorted.size <= 3) { "Reconcile unfinished swap before pruning" }
        val valid = sorted.filter { now - it.dateMs <= 30L * 86_400_000 }
        for (row in sorted) if (row !in valid) files.delete(row.name)
        return valid
    }

    private inline fun <T> transaction(block: () -> T): T {
        check(!busy && !uncertain)
        busy = true
        uncertain = true
        try {
            return block().also { uncertain = false }
        } finally {
            busy = false
        }
    }
}
