package studio.apps.chat.thread

import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.live.unknownHeader
import studio.engine.director.DirectorState
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.SysEvent
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber
import java.lang.ref.WeakReference

private const val EMPTY = 0

/** Fold only the selected thread's revealed pills. The VM may already know about later membership. */
internal class HeaderProjection(
    private val thread: ThreadDef,
    private val cast: Cast,
) {
    private val contacts = cast.contacts.associateBy { it.id }
    private val anonymous = contacts.filterValues { it.kind == ContactKind.UNKNOWN_NUMBER }.keys
    private val peer = thread.members.mapNotNull(contacts::get).firstOrNull { it.kind != ContactKind.ME }
    private val roster = thread.members.toMutableSet()
    private val base = initial()
    private var current = base
    private var size = EMPTY
    private var tail: WeakReference<Item>? = null

    private fun initial(): HeaderState =
        when {
            thread.isAnonymousNumber(anonymous) -> {
                unknownHeader(thread.id, thread.title)
            }

            thread.kind == ThreadKind.GROUP -> {
                HeaderState(
                    ThreadLabel(thread.id, thread.kind, thread.title),
                    members = names(),
                )
            }

            else -> {
                HeaderState(ThreadLabel(thread.id, thread.kind, thread.title, peer?.avatar))
            }
        }

    private fun names(): List<String> =
        roster.mapNotNull { id ->
            contacts[id]?.let { if (id in anonymous) maskedNumber(it.name) else it.name }
        }

    /** One projection per playback and collection. Rebuild if the prefix retreats or its tail changed. */
    fun project(
        items: List<Item>,
        presence: DirectorState.PeerStatus? = null,
    ): HeaderState? {
        val kind = base.label.kind
        if (kind == ThreadKind.GROUP) updateMembers(items)
        if (!thread.preexisting && items.isEmpty()) return null
        if (kind != ThreadKind.CHAT || peer?.kind != ContactKind.PERSON) return current
        if (presence == null) return base
        if (current.online != presence.online || current.lastSeen != presence.lastSeen) {
            current = base.copy(online = presence.online, lastSeen = presence.lastSeen)
        }
        return current
    }

    private fun updateMembers(items: List<Item>) {
        if (size > items.size || (size > EMPTY && tail?.get() !== items[size.dec()])) {
            roster.clear()
            roster.addAll(thread.members)
            size = EMPTY
            current = base
        }
        while (size < items.size) {
            val row = items[size++]
            if (row is Item.Pill && membership(row.event)) {
                current = current.copy(members = names())
            }
        }
        val last = items.lastOrNull()
        if (last != null && tail?.get() !== last) tail = WeakReference(last)
    }

    fun sharedWith(
        player: ContactId,
        contact: ContactId,
        items: List<Item>,
    ): Boolean = project(items) != null && player in roster && contact in roster

    private fun membership(event: SysEvent): Boolean =
        when (event.kind) {
            "group.created" -> {
                val labels = event.fields["members"].orEmpty().split(',') + event.fields["who"].orEmpty()
                val members = labels.mapNotNull(::resolve)
                if (members.isNotEmpty()) {
                    roster.clear()
                    roster.addAll(members)
                }
                members.isNotEmpty()
            }

            "group.added", "group.joined" -> {
                target(event)?.let(roster::add) == true
            }

            "group.removed", "group.left" -> {
                target(event)?.let(roster::remove) == true
            }

            else -> {
                false
            }
        }

    private fun target(event: SysEvent): ContactId? {
        val fields = event.fields
        val label = fields["target"] ?: fields["who"] ?: fields["member"] ?: fields["contact"]
        return label?.let(::resolve)
    }

    private fun resolve(name: String): ContactId? {
        val label = name.trim()
        return cast.resolve(label)?.id ?: contacts.keys.firstOrNull { it.value == label }
    }
}
