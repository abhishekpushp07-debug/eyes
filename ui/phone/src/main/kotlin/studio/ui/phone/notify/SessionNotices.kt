package studio.ui.phone.notify

import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.WallClock
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.phone.lock.ColdOpen
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.Recap
import studio.ui.phone.lock.widgetLines

// One publication keeps lock, shade and banner rows from different playback generations apart.
@Suppress("LongParameterList")
internal data class NoticeFrame(
    val playback: Long,
    val center: NotificationCenter<NoticeTarget> = NotificationCenter(),
    val shade: List<List<Arrival<NoticeTarget>>> = emptyList(),
    val opening: ColdOpen<NoticeTarget>? = null,
    val lock: LockScreen<NoticeTarget>? = null,
    val leading: Leading<NoticeTarget> = Leading(),
    val recap: Recap<NoticeTarget>? = null,
    val burst: BurstFrame? = null,
    val restoredThrough: Int = 0,
)

internal data class NoticeControls(
    val playback: Long,
    val window: BannerWindow = BannerWindow(),
    val scrolling: Boolean = false,
    val resume: Long = Long.MIN_VALUE,
)

/** Identity and flow handles stay fixed. Every screen observes emissions, never a mutable property. */
@Stable
internal class SessionNotices(
    private val session: TitleSession,
    private val title: TitlePack,
    private val clock: WallClock,
    scope: CoroutineScope,
) {
    private val controls = MutableStateFlow(NoticeControls(session.state.value.playback))
    private val pendingBurstDismissals = mutableSetOf<Pair<Long, Int>>()
    private val frames = MutableStateFlow(NoticeFrame(session.state.value.playback))
    val state: StateFlow<NoticeFrame> = frames.asStateFlow()
    val projections = NoticeProjections(state.map { it.center })

    /** Lines of the lock screen as [phone] has them, or the title where it is one phone. */
    fun widgets(phone: TitlePack?): Flow<List<String>>? = session.widgetLines(phone ?: title, state)

    private val arrivals = ArrivalCues(title)
    private val cues =
        merge(
            state.mapNotNull { arrivals.visible(it) },
            session.cues.mapNotNull {
                val snapshot = session.state.value
                if (frames.value.recap == null &&
                    snapshot.restoredRecap == null
                ) {
                    arrivals.focused(it, snapshot)
                } else {
                    null
                }
            },
        )

    /** Ignore rows already revealed before this installation or resume. The session owns ordinary arrivals. */
    fun cues(directed: Boolean): Flow<CueKey> {
        if (!directed) return cues
        val after = session.state.value.view.revealed
        return state.mapNotNull { frame ->
            val live = session.state.value
            val active = live.status == SessionStatus.PLAYING && live.director.mode != DirectorMode.PAUSED
            if (live.playback == frame.playback && active) {
                arrivals.visible(frame, projectedAfter = after)
            } else {
                null
            }
        }
    }

    init {
        scope.launch {
            var feed = PlaybackNotices(title, frames.value.playback)
            session.state
                .combine(controls) { snapshot, input -> snapshot to input }
                .collectLatest { (snapshot, input) ->
                    if (feed.playback != snapshot.playback) feed = PlaybackNotices(title, snapshot.playback)
                    val current = input.takeIf { it.playback == snapshot.playback } ?: NoticeControls(snapshot.playback)
                    project(feed, snapshot, current)
                }
        }
    }

    private suspend fun project(
        feed: PlaybackNotices,
        snapshot: SessionState,
        input: NoticeControls,
    ) {
        do {
            val now = clock.monotonicMs()
            frames.value = feed.advance(snapshot, input, now)
            val next = feed.nextDeadline ?: return
            if (next <= now) return
            delay(next - now)
        } while (session.state.value === snapshot)
    }

    fun environment(
        playback: Long,
        foreground: Boolean,
        openingApp: Boolean,
        scrollingHistory: Boolean,
    ) = change(playback) {
        it.copy(window = it.window.copy(foreground = foreground, openingApp = openingApp), scrolling = scrollingHistory)
    }

    fun bannerFocus(
        playback: Long,
        seq: Long,
        focused: Boolean,
    ) = change(playback) {
        val previous = it.window.accessibilityFocus
        val next =
            if (focused &&
                frames.value.center.banner
                    ?.seq == seq
            ) {
                seq
            } else {
                previous?.takeUnless { id -> id == seq }
            }
        it.copy(window = it.window.copy(accessibilityFocus = next))
    }

    fun window(
        playback: Long,
        window: BannerWindow,
        scrollingHistory: Boolean,
    ) = change(playback) { current ->
        // StateFlow can conflate a swipe and a window refresh before the next projection.
        val pending =
            current.window.dismissed?.takeIf {
                it ==
                    frames.value.center.banner
                        ?.seq
            }
        val next = if (pending == null) window else window.copy(dismissed = pending)
        current.copy(window = next, scrolling = scrollingHistory)
    }

    fun leaveRecap(playback: Long) {
        change(playback) { it.copy(resume = clock.monotonicMs()) }
        session.intent(Intent.DismissRecap(playback))
    }

    fun unlockHome(
        playback: Long,
        home: () -> Unit,
    ) {
        val frame = frames.value
        val current = session.state.value
        if (!interactive(playback, frame, current) || !current.director.locked) return
        if (frame.lock == null && frame.opening == null) return
        session.intent(Intent.Unlock())
        home()
    }

    // A service may invoke a held action before the next composition or notice projection.
    fun acceptsBanner(
        playback: Long,
        seq: Long,
        allowExit: Boolean,
    ): Boolean {
        val frame = frames.value
        val live = session.state.value
        if (live.director.locked || !interactive(playback, frame, live) || !frame.showingAlerts()) return false
        val window = controls.value.takeIf { it.playback == playback }?.window
        if (window?.foreground == false || window?.dismissed == seq) return false
        val current = frame.center.banner
        if (current != null) return current.seq == seq
        // Only a visible timeout exit may still open the same unread row. It cannot be dismissed again.
        return allowExit && frame.timedOutWithUnreadRow(seq)
    }

    private fun NoticeFrame.timedOutWithUnreadRow(seq: Long) =
        center.queue.timedOut == seq && leading.pill == null && shade.any { it.first().seq == seq }

    private fun NoticeFrame.showingAlerts() = opening == null && lock == null && burst == null

    fun dismissBanner(
        playback: Long,
        seq: Long,
    ) {
        val frame = frames.value
        if (!interactive(playback, frame, session.state.value) || frame.center.banner?.seq != seq) return
        change(playback) { it.copy(window = it.window.copy(dismissed = seq)) }
    }

    private fun interactive(
        playback: Long,
        frame: NoticeFrame,
        current: SessionState,
    ): Boolean =
        current.playback == playback && frame.playback == playback && frame.recap == null &&
            current.status == SessionStatus.PLAYING && current.director.mode != DirectorMode.PAUSED &&
            current.director.ending == null

    /** A prior batch can still be in the shade. Only the visible stack owns its floating actions. */
    fun dismissBurst(
        playback: Long,
        sequence: Int,
        index: Int,
    ): Boolean {
        val frame = frames.value
        val burst = frame.burst ?: return false
        val live = session.state.value
        if (burst.sequence != sequence || burst.lines.none { it.index == index && it.label != null }) return false
        if (live.director.locked || !interactive(playback, frame, live)) return false
        val window = controls.value.takeIf { it.playback == playback }?.window
        if (window?.foreground == false) return false
        return dismissBatch(playback, sequence)
    }

    private fun dismissBatch(
        playback: Long,
        sequence: Int,
    ): Boolean {
        val dismissed = session.state.value.viewState.player.dismissedNotices
        pendingBurstDismissals.removeAll { (owner, seq) -> owner != playback || seq in dismissed }
        if (sequence in dismissed || !pendingBurstDismissals.add(playback to sequence)) return false
        session.intent(Intent.DismissNotice(playback, sequence))
        return true
    }

    fun tap(
        playback: Long,
        target: NoticeTarget,
        open: (Ctx) -> Unit,
    ) {
        val frame = frames.value
        val current = session.state.value
        if (!interactive(playback, frame, current)) return
        if (!frame.offers(target)) return
        if (target is NoticeTarget.DismissBurst) {
            dismissBatch(playback, target.sequence)
            return
        }
        target.tap(
            open = route@{ context ->
                val notice = current.director.notices.lastOrNull { it.context == context }
                // The story need not wait where an app from outside has written. Its page is there all the same.
                val known = notice != null || target is NoticeTarget.External || current.waits(context)
                if (!known && (current.director.locked || current.decisionContext != context)) return@route
                if (current.director.locked) session.intent(Intent.Unlock(notice))
                open(context)
            },
            dismiss = { seq -> session.intent(Intent.DismissNotice(playback, seq.toInt())) },
        )
    }

    private fun NoticeFrame.offers(target: NoticeTarget): Boolean =
        (target is NoticeTarget.DismissBurst && burst?.sequence == target.sequence) ||
            leading.pill?.context == target ||
            shade.any { it.first().context == target } ||
            opening?.rows.orEmpty().any { it.newest.context == target }

    /** It came while this phone lay away. No notice was given of it. */
    private fun SessionState.waits(context: Ctx): Boolean =
        Phones.meanwhile(this).conversations.any { OpContext.InThread(it.thread) == context }

    private inline fun change(
        playback: Long,
        transform: (NoticeControls) -> NoticeControls,
    ) {
        if (session.state.value.playback != playback) return
        controls.update { old -> transform(old.takeIf { it.playback == playback } ?: NoticeControls(playback)) }
    }
}
