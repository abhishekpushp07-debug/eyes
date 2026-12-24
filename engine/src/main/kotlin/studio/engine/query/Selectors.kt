package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.LockState
import studio.engine.director.Notice
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.VisibleInfo

public val TitleSession.selectors: Selectors get() = Selectors(state)

/** Only the data for the subscribed screen is projected. All projections start with the revealed prefix. */
public class Selectors(
    private val states: StateFlow<SessionState>,
) {
    public val conversationRows: Flow<PersistentList<ConversationRow>> = states.conversationRows()
    public val threadRows: Flow<PersistentList<ThreadRow>> =
        conversationRows.map { rows -> rows.map { it.row }.toPersistentList() }.distinctUntilChanged()
    public val notices: Flow<PersistentList<Notice>> = select { it.director.notices }
    public val interaction: Flow<InteractionView?> = select { it.interaction }
    public val storyClock: Flow<StoryInstant?> = select { it.view.storyClock }
    public val pins: Flow<Pins> = select { it.visiblePins() }
    public val lock: Flow<LockState> =
        select {
            val state = it.director
            LockState(state.locked, state.lockText, state.ending)
        }

    /** Typed, revealed rows only. A later VM publication cannot expose a grant ahead of the director. */
    public fun groupInfo(thread: ThreadId): Flow<VisibleInfo?> =
        states
            .distinctUntilChanged { previous, next ->
                previous.view.raw === next.view.raw && previous.view.pack === next.view.pack &&
                    previous.view.revealed == next.view.revealed && previous.status == next.status &&
                    previous.playback == next.playback
            }.map { state ->
                val view = state.view
                val active = state.status == SessionStatus.PLAYING || state.status == SessionStatus.EPISODE_ENDED
                view.pack?.takeIf { active }?.let { view.raw.infoAt(it, thread, view.revealed) }
            }.distinctUntilChanged(::sameGroupInfo)

    public fun timeline(ctx: Ctx): Flow<Timeline> =
        states.map { it.timeline(ctx) }.distinctUntilChanged { old, next ->
            // Timelines are append-only. Comparing the tail avoids walking a long unchanged prefix.
            old.items.size == next.items.size && old.items.lastOrNull() === next.items.lastOrNull() &&
                old.typing == next.typing && old.composing == next.composing &&
                old.ready == next.ready && old.draft == next.draft
        }

    /** Localized text and the skin's glyph name for an already revealed attachment. */
    @ConsistentCopyVisibility
    public data class MediaPreview internal constructor(
        public val glyph: String,
        public val text: String,
    ) {
        override fun toString(): String = "MediaPreview(glyph=$glyph)"
    }

    private fun <T> select(project: (SessionState) -> T): Flow<T> = states.map { project(it) }.distinctUntilChanged()
}

private fun sameGroupInfo(
    previous: VisibleInfo?,
    next: VisibleInfo?,
): Boolean {
    if (previous == null || next == null) return previous === next
    return previous.page === next.page && previous.members == next.members &&
        previous.previous == next.previous && previous.changes == next.changes
}

private fun SessionState.timeline(ctx: Ctx): Timeline =
    Timeline(
        view.items(ctx),
        director.typing[ctx],
        director.composing?.takeIf { it.context == ctx },
        director.ready?.takeIf { it.context == ctx },
        director.draft?.takeIf { it.context == ctx },
    )

private fun SessionState.visiblePins(): Pins {
    val inventory = view.raw.inventory
    val visible =
        inventory.pins.filter { (id, pin) ->
            pin.grantedSeq <= view.revealed || view.pack?.pins?.none { it.id == id } == true
        }
    // A bookmark can survive an episode change. Its old sequence alone cannot identify a visible item.
    val saved =
        inventory.playerPins.removingAll { pin ->
            pin.seq > view.revealed ||
                view.items(OpContext.InThread(pin.thread)).binarySearchBy(pin.seq) { it.seq } < START
        }
    return Pins(visible.keys.toPersistentSet(), view.offers.keys.toPersistentSet(), saved)
}

private const val START = 0
