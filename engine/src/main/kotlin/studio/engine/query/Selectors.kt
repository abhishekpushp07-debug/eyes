package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.ItemsPrefix
import studio.engine.director.LockState
import studio.engine.director.Notice
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.Graphemes
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

public val TitleSession.selectors: Selectors get() = Selectors(state)

/** Only the data for the subscribed screen is projected. All projections start with the revealed prefix. */
public class Selectors(
    private val states: StateFlow<SessionState>,
) {
    public val threadRows: Flow<PersistentList<ThreadRow>> = select { it.rows() }
    public val notices: Flow<PersistentList<Notice>> = select { it.director.notices }
    public val interaction: Flow<InteractionView?> = select { it.interaction }
    public val storyClock: Flow<StoryInstant?> = select { it.view.storyClock }
    public val pins: Flow<Pins> = select { it.visiblePins() }
    public val lock: Flow<LockState> =
        select {
            val state = it.director
            LockState(state.locked, state.lockText, state.ending)
        }

    public fun timeline(ctx: Ctx): Flow<Timeline> =
        states.map { it.timeline(ctx) }.distinctUntilChanged { old, next ->
            // Timelines are append-only. Comparing the tail avoids walking a long unchanged prefix.
            old.items.size == next.items.size && old.items.lastOrNull() === next.items.lastOrNull() &&
                old.typing == next.typing && old.composing == next.composing &&
                old.ready == next.ready && old.draft == next.draft
        }

    private fun <T> select(project: (SessionState) -> T): Flow<T> = states.map { project(it) }.distinctUntilChanged()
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
            pin.episode != view.raw.episode.episode || pin.seq > view.revealed ||
                view.items(OpContext.InThread(pin.thread)).binarySearchBy(pin.seq) { it.seq } < START
        }
    return Pins(visible.keys.toPersistentSet(), view.offers.keys.toPersistentSet(), saved)
}

private fun SessionState.rows(): PersistentList<ThreadRow> {
    val world = view.raw
    val rows = mutableListOf<Pair<Int, ThreadRow>>()
    for (thread in world.cast.threads) {
        val source = world.threads[thread.id] ?: continue
        val context = OpContext.InThread(thread.id)
        val items = view.items(context)
        val last = items.lastOrNull() ?: continue
        val read = readThrough[thread.id]?.coerceAtMost(view.revealed)
        val unread = if (read == null) items.size else items.size - ItemsPrefix(source.items, read).size
        val sent = items.lastOrNull { it is Item.Bubble && it.from == world.player }
        val row =
            ThreadRow(
                thread.id,
                thread.title,
                thread.kind,
                Graphemes.take(last.preview(), PREVIEW),
                unread,
                last.at,
                context in director.typing,
                sent?.let { director.receipts[it.seq] },
            )
        rows.add(last.seq to row)
    }
    return rows.sortedByDescending { it.first }.map { it.second }.toPersistentList()
}

private fun Item.preview(): String =
    when (this) {
        is Item.Bubble -> body.preview()
        is Item.CardEarned -> text
        is Item.Narration -> beats.firstOrNull().orEmpty()
        is Item.PlayerAction -> label
        is Item.Pill -> event.fields["text"] ?: event.kind
        is Item.PinDrop -> pin.value
        is Item.SceneHeader -> place.value
        is Item.Deleted -> ""
    }

private fun Body.preview(): String =
    when (this) {
        is Body.Text -> text
        is Body.Media -> caption.ifEmpty { kind }
        is Body.Doc -> name
        is Body.Forward -> what
    }

private const val START = 0
private const val PREVIEW = 80
