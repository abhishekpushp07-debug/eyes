package studio.engine.query

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.groupContact
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Membership
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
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
        is Target.Against -> allowsInfo(pack, target.target)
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

    private fun resolve(value: String): ContactId? = cast.groupContact(value)?.id
}

internal fun sameGroupInfo(
    previous: VisibleInfo?,
    next: VisibleInfo?,
): Boolean {
    if (previous == null || next == null) return previous === next
    return previous.page === next.page && previous.members == next.members &&
        previous.previous == next.previous && previous.changes == next.changes
}

internal fun SessionState.acceptsInfoAnswer(
    prompt: InteractionView,
    page: VisibleInfo,
): Boolean {
    if (decisionContext == null || interaction != prompt) return false
    if (prompt.present != Presentation.TOOL && prompt.present != Presentation.ACTION) return false
    val thread = page.page.thread
    if (director.focus != OpContext.InThread(thread)) return false
    val pack = view.pack ?: return false
    if (!sameGroupInfo(page, view.raw.infoAt(pack, thread, view.revealed))) return false
    val tried =
        view.raw.pending
            .attempt(prompt.index)
            .tried
    return pack.interactions[prompt.index].options.withIndex().any { (index, option) ->
        index !in tried && option.targets.any { it is InfoTarget }
    }
}

/** A tick of the director that changes neither the world nor the reveal must not reconstruct the page. */
internal fun Flow<SessionState>.groupInfo(thread: ThreadId): Flow<VisibleInfo?> =
    distinctUntilChanged { previous, next ->
        previous.view.raw === next.view.raw && previous.view.pack === next.view.pack &&
            previous.view.revealed == next.view.revealed && previous.status == next.status &&
            previous.playback == next.playback
    }.map { state ->
        val view = state.view
        val active = state.status == SessionStatus.PLAYING || state.status == SessionStatus.EPISODE_ENDED
        view.pack?.takeIf { active }?.let { view.raw.infoAt(it, thread, view.revealed) }
    }.distinctUntilChanged(::sameGroupInfo)
