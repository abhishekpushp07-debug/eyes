package studio.engine.query

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.RevealedWorld
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Membership
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import studio.script.model.ir.reveal

/**
 * The VM may have delivered a whole batch ahead of the screen. Reconstruct membership from
 * the displayed prefix, never from the world's current member set. Rewinding removes later facts.
 */
internal fun World.infoAt(
    pack: EpisodePack,
    thread: ThreadId,
    through: Int,
): VisibleInfo? {
    val header = pack.header
    if (episode != EpisodeKey(header.title, header.season, header.episode)) return null
    val page = pack.infoPages.singleOrNull { it.thread == thread } ?: return null
    val bound = minOf(seq, through)
    if (bound < page.visibleFrom || !pageEvidenceVisible(pack, thread, bound)) return null
    val rows = threads[thread]?.items ?: return null
    val history = MemberHistory(thread, cast)
    for (row in rows) {
        if (row.seq > bound) break
        if (row is Item.Pill) history.record(row)
    }
    return page.reveal(bound.toLong(), history.initial, history.events)
}

/**
 * Retry outcomes can shift an automatic drop beyond the earliest possible sequence.
 * Only a reciprocal page and automatic pin link binds the two reveal times. A manual
 * pin may be collected from the page itself, so awaiting that grant would deadlock.
 */
private fun World.pageEvidenceVisible(
    pack: EpisodePack,
    thread: ThreadId,
    through: Int,
): Boolean {
    val key = pack.direction["info.${thread.value}"]?.get("pin") ?: return true
    val id = (key as? JsonPrimitive)?.content?.let { PinId.of(it).getOrNull() } ?: return false
    val pc = pack.ops.indexOfFirst { it is Op.Grant && it.pin == id && it.mode == GrantMode.AUTO }
    if (pc !in pack.ops.indices) return true
    val source = pack.direction["pin.$pc"]?.get("source") as? JsonPrimitive
    if (source?.content != "info(${thread.value})") return true
    return displayedGrant(thread, id, through)
}

private fun World.displayedGrant(
    thread: ThreadId,
    id: PinId,
    through: Int,
): Boolean {
    val grant = inventory.pins[id] ?: return false
    if (grant.grantedSeq > through) return false
    val rows = threads[thread]?.items ?: return false
    val index = rows.binarySearchBy(grant.grantedSeq) { it.seq }
    return (rows.getOrNull(index) as? Item.PinDrop)?.pin == id
}

/** The VM sets the upper bound. The phone must also restrict actions to its displayed prefix. */
internal fun World.allowsInfo(
    pack: EpisodePack,
    target: Target,
): Boolean =
    when (target) {
        is InfoTarget -> infoAt(pack, target.thread, seq)?.target(target.row) == target
        is Target.Sequence -> target.items.all { allowsInfo(pack, it) }
        else -> true
    }

private class MemberHistory(
    private val thread: ThreadId,
    private val cast: Cast,
) {
    val initial = linkedMapOf<ContactId, StoryInstant?>()
    val events = mutableListOf<Membership>()

    init {
        cast.threads
            .firstOrNull { it.id == thread }
            ?.members
            ?.forEach { initial[it] = null }
    }

    fun record(row: Item.Pill) {
        val event = row.event
        val fields = event.fields
        val joined =
            when (event.kind) {
                "group.created" -> return created(fields["members"], fields["who"], row.at)
                "group.added", "group.joined" -> true
                "group.removed", "group.left" -> false
                else -> return
            }
        val member = fields.person()?.let(::resolve) ?: return
        val time = row.at
        if (time != null) {
            events.add(Membership(thread, member, time, row.seq.toLong(), joined))
        } else {
            // Before the first story clock a membership has no defensible added or removed stamp.
            if (joined) initial[member] = null else initial.remove(member)
        }
    }

    private fun Map<String, String>.person(): String? =
        this["target"] ?: this["who"] ?: this["member"] ?: this["contact"]

    private fun created(
        members: String?,
        creator: String?,
        at: StoryInstant?,
    ) {
        val people = (members.orEmpty().split(',') + creator.orEmpty()).mapNotNull(::resolve)
        if (people.isEmpty()) return
        initial.clear()
        events.clear()
        people.forEach { initial[it] = at }
    }

    private fun resolve(value: String): ContactId? {
        val name = value.trim()
        return cast.resolve(name)?.id ?: cast.contacts.firstOrNull { it.id.value == name }?.id
    }
}

private const val DOCUMENT_LINES = 2

/** Only a preview of the first typed page can leave the revealed projection. */
public data class DocumentPreview(
    public val template: String,
    public val pageCount: Int,
    public val firstLines: String,
)

public fun RevealedWorld.documentPreview(
    thread: ThreadId,
    item: Item.Bubble,
): DocumentPreview? {
    val episode = pack ?: return null
    val header = episode.header
    if (raw.episode != EpisodeKey(header.title, header.season, header.episode)) return null
    val asset = (item.body as? Body.Doc)?.asset ?: return null
    val prefix = items(OpContext.InThread(thread))
    if (prefix.getOrNull(prefix.binarySearchBy(item.seq) { it.seq }) !== item) return null
    val document = episode.direction["doc.${asset.value}"] ?: return null
    if (document["id"].documentText() != asset.value || !canPreview(document)) return null
    return document.preview()
}

private fun RevealedWorld.canPreview(document: JsonObject): Boolean {
    val value = document["pin"] ?: return true
    val pin = value.documentText()?.let { PinId.of(it).getOrNull() } ?: return false
    val grant = raw.inventory.pins[pin] ?: return false
    return grant.grantedSeq <= revealed
}

private fun JsonElement?.documentText(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

private fun JsonObject.preview(): DocumentPreview? {
    val template = this["template"].documentText() ?: return null
    val pages = this["pages"] as? JsonArray ?: return null
    if (pages.any { it.documentText() == null }) return null
    val first = pages.firstOrNull().documentText() ?: return null
    val lines = first.lineSequence().take(DOCUMENT_LINES).joinToString("\n")
    return DocumentPreview(template, pages.size, lines).takeIf { lines.isNotBlank() }
}
