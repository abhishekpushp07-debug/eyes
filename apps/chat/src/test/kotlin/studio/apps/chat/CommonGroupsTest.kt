package studio.apps.chat

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import studio.apps.chat.info.commonGroups
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber")
internal class CommonGroupsTest {
    private val player = Contact(ContactId("me"), "Player", kind = ContactKind.ME)
    private val peer = Contact(ContactId("peer"), "Guest")
    private val id = ThreadId("group")
    private val app = AppId("chat")

    @Test
    fun revealedAddRemovalAndRewindChangeTheListWithoutConsultingFutureMembers() =
        runBlocking {
            val group = ThreadDef(id, "Group", ThreadKind.GROUP, "Team", app, listOf(player.id))
            val cast = Cast(listOf(player, peer), listOf(group))
            val added = pill(1, "group.added", peer.name)
            val removed = pill(2, "group.removed", peer.name)
            val rows = flowOf(emptyList(), listOf(added), listOf(added, removed), listOf(added))
            val results = cast.commonGroups(peer.id) { rows }.toList()
            assertEquals(listOf(0, 1, 0, 1), results.map { it.size })
            assertEquals(group.title, results.last().single().text)
        }

    @Test
    fun aPreexistingGroupStopsBeingSharedWhenThePlayerLeaves() =
        runBlocking {
            val members = listOf(player.id, peer.id)
            val group = ThreadDef(id, "Group", ThreadKind.GROUP, "Team", app, members, preexisting = true)
            val cast = Cast(listOf(player, peer), listOf(group))
            val rows = flowOf(emptyList(), listOf(pill(1, "group.left", player.name)))
            val results = cast.commonGroups(peer.id) { rows }.toList()
            assertEquals(listOf(1, 0), results.map { it.size })
        }

    private fun pill(
        seq: Int,
        kind: String,
        target: String,
    ) = Item.Pill(seq, null, SysEvent(kind, mapOf("target" to target)))
}
