package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextStyle
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.ui.phone.lock.ColdOpen
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.coldOpenSurface
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.ReadDwell
import studio.ui.phone.notify.ThreadReadState
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.notify.route
import studio.ui.phone.shell.FocusReporter
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellNavigator
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.statusBar

internal typealias Row = Arrival<ThreadId>

internal fun cardStyle(description: (Row) -> String): NoticeStyle<ThreadId> =
    NoticeStyle(noticeStyle(false).palette, icon = {}, description = description)

internal fun stackStyle(description: (Row) -> String): LockStyle<ThreadId> =
    LockStyle(cardStyle(description), TextStyle.Default, TextStyle.Default, 0, wallpaper = {})

internal class LivePhoneProbe(private val opening: Opening) {
    private val hosts = opening.hosts
    private var phone = PhoneUiState<ThreadId>()
    var focus: ThreadId? = null
        private set
    private val reporter = FocusReporter<ThreadId, ThreadId>(
        route = { app, id -> id.takeIf { hosts[id] == app } },
        scene = { error("scene cannot be a thread") },
        send = { focus = it },
    )
    private fun dispatch(action: PhoneAction<ThreadId>) {
        phone = PhoneReducer.reduce(phone, action)
        reporter.observe(phone, true)
    }
    private val navigator = ShellNavigator<ThreadId, Unit>(::dispatch, {}, {})
    private var center = NotificationCenter<ThreadId>()
    private var seed = ColdOpen<ThreadId>(opening.arrivals.first().at)
    private val cold = mutableStateOf<ColdOpen<ThreadId>?>(seed)
    private val elapsed = mutableStateOf(0L)
    private val current = mutableStateOf<Row?>(null)
    private val now = mutableStateOf(seed.firstMinute)
    private val profile = StatusProfile("", 80, seed.firstMinute)
    private val marks = mutableMapOf<ThreadId, Long>()
    private val shown = mutableMapOf<ThreadId, MutableList<Long>>()
    private var timeMs = 0L
    private var dwell: ReadDwell? = null
    var taps = 0
        private set
    var marksSent = 0
        private set

    // Resolved only in this process. No text, title IDs or digests reach a report.
    private fun description(row: Row) = listOf(row.seq.toString(), row.sender, row.preview).joinToString("\n")

    private fun open(id: ThreadId) {
        navigator.open(hosts.getValue(id), id)
        taps++
    }

    @Composable
    fun render() {
        val locked = cold.value
        if (locked != null) {
            coldOpenSurface(locked, elapsed, stackStyle(::description)) { effect ->
                val id = checkNotNull(effect.routeAndFocus)
                seed = effect.state
                dispatch(PhoneAction.Unlock)
                cold.value = null
                open(id)
            }
        } else {
            androidx.compose.foundation.layout.Column {
                statusBar(now, profile, TextStyle.Default, {}) {}
                bannerOverlay(current, cardStyle(::description), BannerMotion(0, true)) { action ->
                    check(action is BannerAction.Open)
                    action.route(action.context in hosts, ::open, { error("unexpected home") }, { error("missing app") })
                }
            }
        }
    }

    private fun publish(pending: List<Row>) {
        val states = shown.map { (id, seqs) ->
            ThreadReadState(hosts.getValue(id), id, seqs, marks[id] ?: Long.MIN_VALUE)
        }
        val input = NoticeSelection(pending, Badges.counts(states), focus, phone.locked)
        center = center.advance(input, timeMs)
        current.value = center.banner
    }

    fun start(view: ComposeView) {
        reporter.observe(phone, true)
        check(focus == null && phone.locked)
        check(seed.alpha(0L) == 0f)
        elapsed.value = 600L
        view.settleShell(38)
        check(seed.alpha(elapsed.value) == 1f)
        check(view.shellNodes().none { it.noticeDescription() != null })
        check(seed.screen.clock in view.shellText())
    }

    fun arrive(view: ComposeView, event: Delivery): OpeningCheckpoint<ThreadId> {
        val row = event.row
        timeMs += 1600L
        shown.getOrPut(row.context) { mutableListOf() }.add(row.seq)
        now.value = event.at
        publish(listOf(row))
        if (phone.locked) {
            val effect = seed.arrive(row)
            check(effect.cue == row)
            seed = effect.state
            cold.value = seed
            check(seed.rows == center.lockStack)
        }
        view.settleShell(4)
        val expected = row.takeIf { it.context != focus }
        val shownLabels = view.shellNodes().mapNotNull { it.noticeDescription() }
        check(shownLabels == listOfNotNull(expected?.let(::description))) { "notice semantics" }
        return checkpoint(view)
    }

    fun read(view: ComposeView, event: Delivery): OpeningCheckpoint<ThreadId> {
        val row = event.row
        if (focus != row.context) {
            val target = view.shellNodes().single { it.noticeDescription() != null }
            check(target.config[SemanticsActions.OnClick].action?.invoke() == true)
            check(focus == row.context) { "tap focus" }
            check(!phone.locked)
            publish(listOf(row))
        }
        check(center.banner == null && center.lockStack.isEmpty())
        val id = row.context
        val through = marks[id] ?: Long.MIN_VALUE
        val visible = setOf(row.seq)
        val state = dwell?.takeIf { it.thread == id } ?: ReadDwell(id)
        val start = state.observe(timeMs, focus, visible, through)
        check(start.markThrough == null)
        view.settleShell(18)
        val early = start.state.observe(timeMs + 288, focus, visible, through)
        check(early.markThrough == null)
        view.settleShell(1)
        val ready = early.state.observe(timeMs + 304, focus, visible, through)
        check(ready.markThrough == row.seq)
        marks[id] = checkNotNull(ready.markThrough)
        marksSent++
        dwell = ready.state
        publish(emptyList())
        check(view.shellNodes().none { it.noticeDescription() != null })
        return checkpoint(view)
    }

    private fun checkpoint(view: ComposeView): OpeningCheckpoint<ThreadId> {
        val clock = view.shellText().mapNotNull { StoryClock.parse(it).getOrNull() }.single()
        val stack = if (phone.locked) center.lockStack else emptyList()
        return OpeningCheckpoint(focus, stack, center.banner, center.badges.threads, clock)
    }
}

internal fun expectedCheckpoint(
    event: Delivery,
    focus: ThreadId?,
    seen: Set<ThreadId>,
    locked: Boolean,
    read: Boolean,
): OpeningCheckpoint<ThreadId> {
    val row = event.row
    val stack = if (locked) listOf(NoticeGroup(row, 1)) else emptyList()
    val banner = row.takeUnless { locked || read || focus == row.context }
    val badges = seen.associateWith { if (!read && it == row.context) 1 else 0 }
    return OpeningCheckpoint(focus, stack, banner, badges, event.at.clock)
}
