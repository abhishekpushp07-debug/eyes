package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerGesture
import studio.ui.phone.notify.BannerHost
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.ReadDwell
import studio.ui.phone.notify.ThreadReadState
import studio.ui.phone.notify.route
import studio.ui.phone.shell.FocusReporter
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellNavigator
import studio.ui.phone.shell.restore
import studio.ui.phone.shell.snapshot

/** Test-only visibility for the real phone reducer, navigation snapshot and badge policy. */
public object RestoredNoticeBridge {
    public fun counts(
        owners: Map<ThreadId, AppId>,
        snapshots: List<Pair<ThreadId, List<Long>>>,
        marks: Map<ThreadId, Long>,
    ): Pair<Map<ThreadId, Int>, Map<AppId, Int>> {
        val input =
            snapshots.map { (thread, rows) ->
                ThreadReadState(owners.getValue(thread), thread, rows, marks[thread] ?: Long.MIN_VALUE)
            }
        val counts = Badges.counts(input)
        return counts.threads to counts.apps
    }

    public fun dwell(
        thread: ThreadId,
        visible: Set<Long>,
        saved: Long,
    ): Long? {
        val start = ReadDwell(thread).observe(0L, thread, visible, saved)
        check(start.state.observe(299L, thread, visible, saved).markThrough == null)
        return start.state.observe(300L, thread, visible, saved).markThrough
    }

    public fun <R> roundTrip(
        source: Pair<ThreadId, Long>,
        destination: (ThreadId, Long) -> Pair<AppId, List<R>>,
        valid: (AppId, R) -> Boolean,
        context: (AppId, R) -> ThreadId?,
    ): Pair<R?, ThreadId?> {
        val (thread, seq) = source
        val row = Arrival(seq, thread, "", "")
        val input = NoticeSelection(listOf(row), BadgeCounts())
        val center = NotificationCenter<ThreadId>().advance(input, 0L)
        val action = BannerHost(center.banner).gesture(seq, BannerGesture.TAP)
        check(action is BannerAction.Open)
        var phone = PhoneUiState<R>(locked = false)
        val nav = ShellNavigator<R, Unit>({ phone = PhoneReducer.reduce(phone, it) }, {}, {})
        action.route(true, { id ->
            val (owner, path) = destination(id, seq)
            nav.open(owner, path.first())
            path.drop(1).forEach(nav::push)
        }, nav::home, { error("unexpected missing owner") })
        val resume = phone.snapshot().restore(valid)
        var focus: ThreadId? = null
        val reporter = FocusReporter<R, ThreadId>(context, { error("not a scene") }, { focus = it })
        reporter.observe(resume, resumed = true)
        return (resume.current as? PhoneRoute.App)?.route to focus
    }
}
