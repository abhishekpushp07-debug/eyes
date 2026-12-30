package studio.ui.phone.notify

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.director.notice
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.phone.lock.ColdOpen
import studio.ui.phone.lock.Recap
import studio.ui.phone.lock.SeenNotices
import studio.ui.phone.lock.midLock
import studio.ui.phone.lock.opening
import studio.ui.phone.shell.shadeGroups
import kotlin.math.roundToLong
import studio.engine.director.Recap as DirectorRecap

/** Sequence identities and dismissal/read presentation belong to this single playback. */
internal class PlaybackNotices(
    private val title: TitlePack,
    val playback: Long,
) {
    private val source = DirectorNotices(title)
    private val pacing = title.manifest.pacing
    private var lastView: RevealedWorld? = null
    private lateinit var prefix: NoticePrefix
    private var bursts = BurstPlayback()
    private var center = NotificationCenter<NoticeTarget>()
    private var lead = Leading<NoticeTarget>()
    private var seen = SeenNotices()
    private var hand: Int? = null
    private var recap: Recap<NoticeTarget>? = null
    private var waitingForRestore = true
    private var paused = false

    // The page the engine asked for last. The same one is not built again.
    private var asked: DirectorRecap? = null
    private var resumedAt = Long.MIN_VALUE
    private var firstAt: Long? = null
    var nextDeadline: Long? = null
        private set

    fun advance(
        snapshot: SessionState,
        input: NoticeControls,
        now: Long,
    ): NoticeFrame {
        nextDeadline = null
        if (snapshot.status != SessionStatus.PLAYING) return NoticeFrame(playback)
        val state = snapshot.director
        updatePrefix(snapshot)
        val marks = snapshot.readThrough.mapValues { it.value.toLong() }
        val dismissed = snapshot.viewState.player.dismissedNotices
        val ids = if (dismissed.isEmpty()) emptySet() else dismissed.mapTo(mutableSetOf()) { it.toLong() }
        resume(snapshot, now, ids)
        val selected = source.select(state, prefix, marks, ids)
        restoreRecap(snapshot, selected, now)
        if (input.resume >= resumedAt || state.ending != null) recap = null
        val notices = afterGap(snapshot, selected, now)
        val active = input.window.foreground && !paused && recap == null
        val window = input.window.copy(foreground = active)
        val burst = bursts.advance(notices, window, now, ids)
        center = center.advance(notices, now, window.copy(openingApp = window.openingApp || burst != null))
        val timeout = center.queue.deadlineMs()?.takeUnless { center.queue.active == window.accessibilityFocus }
        nextDeadline = listOfNotNull(nextDeadline, timeout, bursts.deadlineMs).minOrNull()
        if (active) {
            val shown = if (state.locked) standardRows(notices) else listOfNotNull(center.banner)
            seen = seen.showed(shown)
        }
        lead = lead.follow(state, notices, center.banner, input.scrolling, pendingInput(snapshot))
        return NoticeFrame(
            playback,
            center,
            shadeGroups(notices.notices, notices.focus, { it.seq }, { it.context }),
            opening(snapshot, notices),
            state.midLock(snapshot.view, center),
            lead,
            recap,
            burst,
            snapshot.restoredThrough,
        )
    }

    private fun opening(
        snapshot: SessionState,
        notices: NoticeSelection<NoticeTarget>,
    ): ColdOpen<NoticeTarget>? {
        val lock = snapshot.openingWithMetadata(notices) ?: return null
        return lock.copy(rows = cameMeanwhile(snapshot).addingAll(lock.rows))
    }

    /** What reached a phone while it lay away waits on its lock screen. Nobody was told, so it is in no other list. */
    private fun cameMeanwhile(snapshot: SessionState): PersistentList<NoticeGroup<NoticeTarget>> =
        Phones
            .meanwhile(snapshot)
            .conversations
            .mapNotNull { waiting ->
                val notice = title.notice(OpContext.InThread(waiting.thread), waiting.newest)
                source.revealedArrival(notice, prefix)?.let { NoticeGroup(it, waiting.unread) }
            }.toPersistentList()

    private fun restoreRecap(
        snapshot: SessionState,
        selected: NoticeSelection<NoticeTarget>,
        now: Long,
    ) {
        val state = snapshot.director
        if (!waitingForRestore || state.mode == DirectorMode.PAUSED || state.gate != null) return
        waitingForRestore = false
        val saved = snapshot.restoredRecap ?: return
        val published =
            selected.notices.filter {
                !it.yourTurn && (it.seq shr Int.SIZE_BITS) <= snapshot.restoredThrough
            }
        val outstanding = published.lastOrNull { it.context is NoticeTarget.Open && it.context != selected.focus }
        val passive = published.filterNot { it.context is NoticeTarget.Open }
        val earlier = saved.lastNotices.mapNotNull { source.revealedArrival(it, prefix) } + passive
        resumedAt = now
        recap = Recap.returning(snapshot.storyClock, earlier, outstanding)
    }

    private fun updatePrefix(snapshot: SessionState) {
        if (lastView == null && snapshot.restoredThrough > START) {
            // Parts of a batch share the same source sequence. Cover every part of the saved row.
            val through = (snapshot.restoredThrough.toLong() shl Int.SIZE_BITS) + Int.MAX_VALUE
            center = NotificationCenter(queue = BannerQueue(seenThrough = through))
            bursts = BurstPlayback(snapshot.restoredThrough)
        }
        if (snapshot.view !== lastView) {
            // What was seen on the phone that was laid down is not told again on this one.
            val taken = Phones.inHand(snapshot)?.since
            if (taken != hand) seen = SeenNotices()
            hand = taken
            prefix = source.prefix(snapshot.view) { place, seq -> Phones.holds(snapshot, place, seq) }
            lastView = snapshot.view
        }
    }

    private fun pendingInput(snapshot: SessionState): Arrival<NoticeTarget>? {
        val state = snapshot.director
        val waiting =
            if (state.mode == DirectorMode.WAITING_FOCUS) {
                state.notices
                    .lastOrNull()
                    ?.takeIf { it.seq == null }
                    ?.context
            } else {
                snapshot.decisionContext
            }
        if (waiting == null || waiting == state.focus || waiting == OpContext.InScene) return null
        return source.waiting(waiting, state.revealed)
    }

    /** The recap can be shown while unlocked. Do not carry any lock-only text into it. */
    private fun standardRows(notices: NoticeSelection<NoticeTarget>): List<Arrival<NoticeTarget>> =
        center.lockStack.map { group ->
            val row = group.newest
            if (row.seq in notices.presentation.lockPreviews) notices.notices.first { it.seq == row.seq } else row
        }

    /** The engine alone says when there is a page and when it is over. Here it only gets its rows. */
    private fun resume(
        snapshot: SessionState,
        now: Long,
        dismissed: Set<Long>,
    ) {
        val state = snapshot.director
        if (state.mode == DirectorMode.PAUSED) {
            paused = true
            return
        }
        if (paused) seen = seen.dismissBursts(dismissed)
        paused = false
        val page = state.recap?.takeIf { it.page }
        if (page === asked) return
        asked = page
        // After a restore the page of the save is on the screen, and it stays until he leaves it.
        if (snapshot.restoredRecap != null) return
        resumedAt = now
        recap = page?.let { seen.recap(it, state, source, snapshot.storyClock, prefix) }
    }

    /** Only a waiting input can open without a gap. Incoming items have already waited in the director. */
    private fun afterGap(
        snapshot: SessionState,
        selected: NoticeSelection<NoticeTarget>,
        now: Long,
    ): NoticeSelection<NoticeTarget> {
        val state = snapshot.director
        if (!state.locked || state.revealed != START || selected.notices.isEmpty()) return selected
        if (state.notices.any { it.seq != null }) return selected
        val since = firstAt ?: now.also { firstAt = it }
        val gap = openingDelay(state.pace)
        if (now >= since + gap) return selected
        nextDeadline = since + gap
        return selected.copy(notices = emptyList())
    }

    private fun openingDelay(pace: Pace): Long =
        when (pace) {
            Pace.NORMAL -> pacing.bubbleGapMs
            Pace.FAST -> (pacing.bubbleGapMs * pacing.fastMultiplier).roundToLong()
            Pace.INSTANT -> NO_GAP
        }

    private companion object {
        const val START = 0
        const val NO_GAP = 0L
    }
}

/** A phone is taken up at its own hour, also at one before the first line of the episode. */
private fun SessionState.openingWithMetadata(notices: NoticeSelection<NoticeTarget>): ColdOpen<NoticeTarget>? {
    val own = view.storyClock.takeIf { Phones.inHand(this) != null }
    return director.opening(view, notices, view.episodeDate, firstAuthoredTime = own ?: view.openingMinute)
}
