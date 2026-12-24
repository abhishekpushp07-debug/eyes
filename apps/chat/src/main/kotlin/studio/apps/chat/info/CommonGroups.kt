package studio.apps.chat.info

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import studio.apps.chat.thread.HeaderProjection
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind

/** A visible conversation may outlive either person's membership. Reuse the header's revealed roster. */
internal fun Cast.commonGroups(
    peer: ContactId?,
    items: (ThreadId) -> Flow<List<Item>>,
): Flow<List<InfoLine>> {
    val player = contacts.singleOrNull { it.kind == ContactKind.ME }
    val groups = threads.filter { it.kind == ThreadKind.GROUP }
    if (player == null || peer == null || groups.isEmpty()) return flowOf(emptyList())
    val membership =
        groups.map { group ->
            val roster = HeaderProjection(group, this)
            val line = InfoLine(group.title)
            items(group.id)
                .map { rows ->
                    line.takeIf { roster.sharedWith(player.id, peer, rows) }
                }.distinctUntilChanged()
        }
    return combine(membership) { it.filterNotNull() }
}
