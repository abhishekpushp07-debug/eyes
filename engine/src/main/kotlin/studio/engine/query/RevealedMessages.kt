package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentHashMapOf
import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.RevealedWorld
import studio.engine.search.GroupLabelIndex
import studio.engine.search.allowedSearchOptions
import studio.engine.search.submitSearchOption
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import java.lang.ref.WeakReference

/** Identifiers only. Seeds, archive conversations, player output and control events never raise a badge. */
public fun RevealedWorld.incomingMessages(): PersistentMap<ThreadId, PersistentList<Int>> = incoming

/** Search only rendered group labels. Returned positions belong to this page, never to a timeline. */
public fun displayedGroupRows(
    thread: ThreadId,
    labels: PersistentList<String>,
): (String) -> PersistentList<Int> = GroupLabelIndex(thread, labels)::find

internal typealias IncomingIds = PersistentMap<ThreadId, PersistentList<Int>>

/** Retain only immutable sequence ids and a weak identity. A new branch, restart or rewind always rebuilds. */
internal class IncomingCursor {
    private var source = WeakReference<World>(null)
    private var playback = Long.MIN_VALUE
    private var through = BEFORE_START
    private var previous: IncomingIds = persistentHashMapOf()

    @Synchronized
    fun advance(
        view: RevealedWorld,
        generation: Long,
    ): IncomingIds {
        val same = source.get() === view.raw && playback == generation
        if (same && through == view.revealed) return previous
        previous =
            if (same && through < view.revealed) {
                view.collectIncomingMessages(through, previous)
            } else {
                source = WeakReference(view.raw)
                view.incomingMessages()
            }
        playback = generation
        through = view.revealed
        return previous
    }
}

internal fun RevealedWorld.collectIncomingMessages(
    through: Int = BEFORE_START,
    previous: IncomingIds = persistentHashMapOf(),
): IncomingIds {
    require(through >= BEFORE_START)
    val result = persistentHashMapOf<ThreadId, PersistentList<Int>>().builder()
    for (thread in raw.cast.threads) {
        val prefix = items(OpContext.InThread(thread.id))
        if (!thread.preexisting && prefix.isEmpty()) continue
        val earlier = previous[thread.id] ?: persistentListOf()
        result[thread.id] =
            if (thread.kind == ThreadKind.ARCHIVE) persistentListOf() else prefix.received(raw.player, through, earlier)
    }
    return result.build()
}

private fun List<Item>.received(
    player: ContactId,
    through: Int,
    earlier: PersistentList<Int>,
): PersistentList<Int> {
    if (isEmpty() || last().seq <= through) return earlier
    val index = binarySearchBy(through) { it.seq }
    val start = if (index < FIRST_LIVE) index.inv() else index.inc()
    val rows = earlier.builder()
    for (position in start until size) {
        val item = this[position]
        val sender =
            when (item) {
                is Item.Bubble -> item.from
                is Item.Deleted -> item.from
                else -> continue
            }
        if (sender != player) rows.add(item.seq)
    }
    return rows.build()
}

private const val FIRST_LIVE = 0

private const val BEFORE_START = -1

/** Only choices supported by a message already on this playback can be confirmed. */
public fun TitleSession.searchOptions(
    frame: SessionState,
    misses: Int,
    elapsedMs: Long,
): PersistentList<OptionView> = allowedSearchOptions(frame, misses, elapsedMs)

public fun TitleSession.confirmSearchOption(
    frame: SessionState,
    option: OptionView,
    misses: Int,
    elapsedMs: Long,
    completed: (Boolean) -> Unit,
): Boolean = submitSearchOption(frame, option, misses, elapsedMs, completed)

/** A cross can select any visible source, even if no option names its kind. Other tools offer only live kinds. */
internal fun TitleSession.permitsAnswer(
    frame: SessionState,
    input: Input.Submit,
    targets: List<Target>,
): Boolean {
    val prompt = frame.interaction ?: return false
    if (prompt.present == Presentation.TOOL && prompt.tool == "cross") {
        return visibleCrossSubmission(frame, input)
    }
    return targets.any { it::class == input.target::class } && validMessage(frame, input)
}

private fun TitleSession.validMessage(
    frame: SessionState,
    input: Input.Submit,
): Boolean {
    val target = input.target as? Target.Message ?: return !input.saved
    val seq = input.seq ?: return false
    val rows = frame.view.items(OpContext.InThread(target.thread))
    val row = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.Bubble ?: return false
    if (input.saved && !frame.holdsRow(input, target.thread, seq)) return false
    return seq >= FIRST_ARGUMENT_ROW || archiveFragment(frame, target.thread, row) != null
}

private fun SessionState.holdsRow(
    input: Input.Submit,
    thread: ThreadId,
    seq: Int,
): Boolean {
    val world = view.raw
    val episode = world.episode.episode
    if (input.episode != null && input.episode != episode) return false
    return world.inventory.playerPins.any { it.episode == episode && it.thread == thread && it.seq == seq }
}
