package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentHashMapOf
import kotlinx.collections.immutable.persistentListOf
import studio.engine.bench.BENCH
import studio.engine.bench.visibleSound
import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.director.RevealedWorld
import studio.engine.edit.held
import studio.engine.edit.onScreen
import studio.engine.search.GroupLabelIndex
import studio.engine.search.allowedSearchOptions
import studio.engine.search.submitSearchOption
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.standsOnPage
import studio.engine.vm.Input
import studio.engine.vm.firstMessageSequence
import studio.engine.vm.messageSequences
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.Nothing
import studio.script.model.ir.OpContext
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import java.lang.ref.WeakReference

/**
 * Identifiers only. Seeds, archive conversations, player output and control events never raise a badge.
 * A conversation on a phone that is not in hand is left out.
 */
public fun RevealedWorld.incomingMessages(): PersistentMap<ThreadId, PersistentList<Int>> = incomingInHand

/** A notification can precede disclosure. Keep its badge out of incomingMessages and search. */
public fun SessionState.unreadCount(thread: ThreadId): Int =
    view.incomingMessages().unread(thread, readThrough[thread]?.toLong() ?: Long.MIN_VALUE, brings(thread) == true)

internal fun ThreadKind.acceptsNotices(): Boolean = this != ThreadKind.APP && !silent()

/** Nothing in it can be unread: an old conversation, or words that were spoken. */
private fun ThreadKind.silent(): Boolean = this == ThreadKind.ARCHIVE || this == ThreadKind.CALL

internal fun DirectorState.waitingIn(thread: ThreadId): Notice? =
    notices.lastOrNull { notice ->
        (notice.context as? OpContext.InThread)?.id == thread &&
            notice.kind != NoticeKind.APP && notice.kind != NoticeKind.REMINDER &&
            (notice.seq?.let { it > revealed } ?: (notice.sender == null && notice.kind == NoticeKind.MESSAGE))
    }

internal fun IncomingIds.unread(
    thread: ThreadId,
    through: Long,
    waiting: Boolean,
): Int {
    val ids = this[thread].orEmpty()
    val index = ids.binarySearchBy(through) { it.toLong() }
    val revealed = ids.size - if (index >= FIRST_LIVE) index.inc() else index.inv()
    return if (waiting) revealed.inc() else revealed
}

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
                view.incoming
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
            if (thread.kind.silent()) persistentListOf() else prefix.received(raw.player, through, earlier)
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
        if (item.receivedBy(player)) rows.add(item.seq)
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

/** An argument can select any visible source, even if no option names its kind. Other tools offer only live kinds. */
internal fun TitleSession.permitsAnswer(
    frame: SessionState,
    input: Input.Submit,
    targets: List<Target>,
): Boolean {
    val prompt = frame.question(input.interaction) ?: return false
    if (input.target == Nothing) return Nothing in targets && frame.isSilent(prompt.index)
    if (prompt.present == Presentation.TOOL && prompt.handsInPieces) {
        return visibleCrossSubmission(frame, input)
    }
    if (prompt.tool == BENCH && !visibleSound(frame, input.target)) return false
    return targets.any { it::class == input.target::class } && validMessage(frame, input)
}

private fun TitleSession.validMessage(
    frame: SessionState,
    input: Input.Submit,
): Boolean {
    val target = input.target as? Target.Message ?: return !input.saved && shows(frame, input.target, input.seq)
    val seq = input.seq ?: return false
    if (input.saved && !frame.holdsRow(input, target.thread, seq)) return false
    return showsRow(frame, target.thread, seq, input.saved)
}

/** A message inside a phrase, a panel or a set is no more visible than alone. Its row is the one the machine will read. */
private fun TitleSession.shows(
    frame: SessionState,
    target: Target,
    seq: Int?,
): Boolean {
    val world = frame.view.raw
    return when (target) {
        is Target.Message -> {
            showsRow(frame, target.thread, seq ?: world.firstMessageSequence(target) ?: return false)
        }

        is SetOf -> {
            val rows = world.messageSequences(target.items.filterIsInstance<Target.Message>())
            target.items.all { shows(frame, it, rows[it]) }
        }

        is PostTarget -> {
            frame.view.standsOnPage(target.id, past.read(frame))
        }

        is CommentTarget -> {
            frame.view.standsOnPage(target.id, past.read(frame))
        }

        else -> {
            target.parts().all { shows(frame, it, seq.takeIf { target !is Target.Sequence }) }
        }
    }
}

/** An open message with the words it has now. What he [kept] stands with the words of then, also when it came down since. */
private fun TitleSession.showsRow(
    frame: SessionState,
    thread: ThreadId,
    seq: Int,
    kept: Boolean = false,
): Boolean {
    val context = OpContext.InThread(thread)
    val row = (if (kept) frame.held(thread, seq) else frame.view.onScreen(context, seq)) ?: return false
    return row.seq >= FIRST_ARGUMENT_ROW || archiveFragment(frame, thread, row) != null
}

private fun SessionState.holdsRow(
    input: Input.Submit,
    thread: ThreadId,
    seq: Int,
): Boolean {
    val world = view.raw
    val episode = world.episode.episode
    if (input.episode != null && input.episode != episode) return false
    return PlayerPin(thread, seq, episode) in world.inventory.playerPins
}
