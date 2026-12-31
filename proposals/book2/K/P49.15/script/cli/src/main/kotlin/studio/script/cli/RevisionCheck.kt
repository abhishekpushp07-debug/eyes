package studio.script.cli

import studio.script.cli.CheckDraft.Finding
import studio.script.cli.CheckDraft.Level

internal interface RevisionInputs : CheckDraft.Inputs {
    val occurrence: Any
    fun resolve(tag: String): Pair<DiffSince.Revision, DiffSince.Revision>?
}

/** Pin the tag and both occurrences independently before enrolling the title. */
internal fun revisionCheck(
    tag: String,
    baseline: Any,
    current: Any,
    enroll: (String) -> RevisionInputs?,
): CheckDraft = revisionCheck(tag, baseline, current, {}, enroll)

/** The local observer receives the exact candidate used by Doctor. Discard it if preflight fails. */
internal fun <T : Any> revisionCheck(
    tag: String,
    baseline: T,
    current: T,
    compared: (DiffSince.Projection<T>) -> Unit,
    enroll: (String) -> RevisionInputs?,
): CheckDraft = CheckDraft(enroll = { title ->
    val input = requireNotNull(enroll(title))
    var active = true
    fun live(): Boolean {
        if (!active) return false
        // A failed or throwing observation cannot be undone by a later provider.
        active = false
        active = input.occurrence === current && input.current() && input.occurrence === current
        return active
    }
    require(baseline !== current && live())
    val inventory = input.episodes.snapshot()
    val keys = inventory.map { it.season to it.number }.toSet()

    object : CheckDraft.Inputs by input {
        override val episodes = inventory

        override fun doctor(): List<Finding>? {
            val findings = input.doctor()
            if (!live()) return null
            var unchanged = { false }
            val diff = DiffSince { name ->
                val (before, after) = input.resolve(name) ?: return@DiffSince null
                val rows = after.episodes.snapshot()
                // Compare the exact rows used to check title and inventory, then recheck the source.
                unchanged = { rows == after.episodes.snapshot() }
                val actual = rows.map { row ->
                    val header = row.pack.header
                    require(header.title.value == title)
                    header.season.value to header.episode
                }
                require(keys.size == inventory.size && actual.size == keys.size && actual.toSet() == keys)
                before to after.copy(episodes = rows)
            }
            val result = diff.project(tag, baseline, current)
            if (!live() || result == null || !unchanged()) return null
            if (findings.isNullOrEmpty()) return findings
            compared(result)
            if (!result.seasonBreak) return findings
            return listOf(Finding(Level.WARN, "Season break, writer signature required")) + findings
        }

        override fun current() = live() && inventory == input.episodes.snapshot() && live()
    }
})

// Check the advertised count even for a provider whose iterator silently ends early.
private fun <T> List<T>.snapshot(): List<T> = buildList {
    val count = this@snapshot.size
    for (row in this@snapshot) {
        require(size < count)
        add(row)
    }
    require(size == count && this@snapshot.size == count)
}
