package studio.engine.world

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId

/** The small subset of an episode's thread history relevant to the next opening. */
internal data class SeasonRow(
    val seq: Int,
    val thread: ThreadId,
    val change: SeasonChange = SeasonChange.Activity,
)

internal sealed interface SeasonChange {
    /** An ordinary item makes a thread visible without retaining its contents. */
    data object Activity : SeasonChange

    data class Joined(
        val contact: ContactId,
    ) : SeasonChange

    data class Removed(
        val contact: ContactId,
    ) : SeasonChange

    /** Only explicit labels belong here. A blank label clears the previous one. */
    data class Presence(
        val contact: ContactId,
        val line: String,
    ) : SeasonChange

    data class Named(
        val contact: ContactId,
        val name: String,
    ) : SeasonChange
}

/** Checked cast defaults. Include an empty list for a thread with no initial members. */
internal class SeasonRoster(
    contacts: Set<ContactId>,
    defaults: Map<ThreadId, List<ContactId>>,
    preexisting: Set<ThreadId>,
) {
    val contacts: Set<ContactId> = buildSet { addAll(contacts) }
    val defaults: Map<ThreadId, List<ContactId>> =
        buildMap {
            for ((id, people) in defaults) put(id, buildList { addAll(people) })
        }
    val preexisting: Set<ThreadId> = buildSet { addAll(preexisting) }
}

/**
 * An immutable episode boundary. Start from the checked roster once per season.
 * A later episode inherits this value, including groups whose last member left.
 */
@ConsistentCopyVisibility
internal data class SeasonFacts private constructor(
    val members: Map<ThreadId, List<ContactId>>,
    val presence: Map<ContactId, String>,
    val names: Map<ContactId, String>,
    val threads: Set<ThreadId>,
) {
    /**
     * [revealed] contains positive, episode-local thread item sequences from the
     * director. Seeds, app rows and scene rows do not belong in that set.
     * The history may be grouped by thread. Resolve every requested row exactly
     * once, then restore global order before updating contact-wide labels.
     */
    fun afterEpisode(
        roster: SeasonRoster,
        history: Iterable<SeasonRow>,
        revealed: Set<Int>,
    ): Outcome<SeasonFacts> {
        val requested = revealed.toSet()
        val selected = sortedMapOf<Int, SeasonRow>()
        for (row in history) {
            if (row.seq !in requested) continue
            if (row.seq <= 0 || selected.put(row.seq, row) != null) {
                return invalid("Invalid or ambiguous revealed thread sequence")
            }
        }
        if (selected.size != requested.size) return invalid("Missing revealed thread item")

        val next = Snapshot(this)
        for (row in selected.values) {
            if (!next.open(row.thread, roster)) return invalid("Unknown thread or invalid roster")
            if (!next.apply(row, roster.contacts)) return invalid("Invalid revealed contact change")
        }
        return Outcome.Ok(next.freeze())
    }

    companion object {
        fun start(roster: SeasonRoster): Outcome<SeasonFacts> {
            val first = Snapshot()
            for (id in roster.preexisting) {
                if (!first.open(id, roster)) return invalid("Invalid initial thread roster")
            }
            return Outcome.Ok(first.freeze())
        }

        private fun invalid(message: String): Outcome.Err =
            Outcome.Err(listOf(Problem(ProblemCode.ENGINE_INVARIANT, Severity.ERROR, message)))
    }

    /** All mutable state is private to one fold, including failures halfway through. */
    private class Snapshot(previous: SeasonFacts? = null) {
        private val groups = linkedMapOf<ThreadId, MutableSet<ContactId>>()
        private val presence = previous?.presence.orEmpty().toMutableMap()
        private val names = previous?.names.orEmpty().toMutableMap()

        init {
            previous?.members?.forEach { (thread, people) -> groups[thread] = people.toMutableSet() }
        }

        fun open(thread: ThreadId, roster: SeasonRoster): Boolean {
            if (thread in groups) return true
            val initial = roster.defaults[thread] ?: return false
            val people = initial.toMutableSet()
            if (people.size != initial.size || !roster.contacts.containsAll(people)) return false
            groups[thread] = people
            return true
        }

        fun apply(row: SeasonRow, contacts: Set<ContactId>): Boolean {
            val people = groups.getValue(row.thread)
            when (val change = row.change) {
                SeasonChange.Activity -> Unit
                is SeasonChange.Joined -> {
                    if (change.contact !in contacts) return false
                    people.add(change.contact)
                }
                is SeasonChange.Removed -> {
                    if (change.contact !in contacts) return false
                    people.remove(change.contact)
                }
                is SeasonChange.Presence -> {
                    if (change.contact !in contacts) return false
                    if (change.line.isBlank()) {
                        presence.remove(change.contact)
                    } else {
                        presence[change.contact] = change.line
                    }
                }
                is SeasonChange.Named -> {
                    if (change.contact !in contacts || change.name.isBlank()) return false
                    names[change.contact] = change.name
                }
            }
            return true
        }

        fun freeze(): SeasonFacts =
            SeasonFacts(
                members =
                    buildMap {
                        for ((id, people) in groups) put(id, buildList { addAll(people) })
                    },
                presence = buildMap { putAll(presence) },
                names = buildMap { putAll(names) },
                threads = buildSet { addAll(groups.keys) },
            )
    }
}
