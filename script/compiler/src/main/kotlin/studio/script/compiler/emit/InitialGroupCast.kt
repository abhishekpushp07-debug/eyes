package studio.script.compiler.emit

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.CheckedSeason
import studio.script.compiler.read.TitleSource
import studio.script.compiler.sem.EventKinds
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.groupContact
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent

/** Keep the authored cast intact for resolution, and give the player the opening roster. */
internal fun initialGroupCast(
    source: TitleSource,
    seasons: List<CheckedSeason>,
    problems: MutableList<Problem>,
): Cast {
    val cast = source.cast
    val groups =
        cast.threads
            .filter { it.kind == ThreadKind.GROUP && it.members.isNotEmpty() }
            .map { it.id }
            .toSet()
    if (groups.isEmpty()) return cast
    val first = firstGroupMemberships(cast, seasons, groups)
    val threads =
        cast.threads.mapIndexed { threadIndex, thread ->
            val members =
                thread.members.filterIndexed { index, member ->
                    val joinsLater = first[thread.id to member] == true
                    if (joinsLater) {
                        problems.add(
                            Problem(
                                ProblemCode.BIND_INVALID,
                                Severity.WARNING,
                                "Group '${thread.written}' lists '$member' as an initial member before their first join.",
                                source.ref("threads[$threadIndex].members[$index]"),
                            ),
                        )
                    }
                    !joinsLater
                }
            if (members.size == thread.members.size) {
                thread
            } else {
                ThreadDef(
                    thread.id,
                    thread.written,
                    thread.kind,
                    thread.title,
                    thread.host,
                    members,
                    thread.preexisting,
                )
            }
        }
    return Cast(cast.contacts, threads)
}

private fun firstGroupMemberships(
    cast: Cast,
    seasons: List<CheckedSeason>,
    groups: Set<ThreadId>,
): Map<Pair<ThreadId, ContactId>, Boolean> =
    buildMap {
        for (episode in seasons.asSequence().flatMap { it.episodes }) {
            var group: ThreadId? = null
            for (op in episode.pack.ops) {
                when (op) {
                    is Op.Enter -> {
                        group = (op.context as? OpContext.InThread)?.id?.takeIf { it in groups }
                    }

                    is Op.Sys -> {
                        val thread = group ?: continue
                        val joined = op.event.kind == EventKinds.GROUP_ADDED || op.event.kind == EventKinds.GROUP_JOINED
                        for (label in op.event.memberLabels()) {
                            val member = cast.groupContact(label)?.id ?: continue
                            putIfAbsent(thread to member, joined)
                        }
                    }

                    else -> {
                        Unit
                    }
                }
            }
        }
    }

private fun SysEvent.memberLabels(): List<String> =
    when (kind) {
        EventKinds.GROUP_CREATED -> {
            fields["members"].orEmpty().split(',') + listOfNotNull(fields["who"])
        }

        EventKinds.GROUP_ADDED, EventKinds.GROUP_JOINED, EventKinds.GROUP_REMOVED, EventKinds.GROUP_LEFT -> {
            listOfNotNull(fields["target"] ?: fields["who"] ?: fields["member"] ?: fields["contact"])
        }

        else -> {
            emptyList()
        }
    }
