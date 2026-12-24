package studio.ui.phone

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerGesture
import studio.ui.phone.notify.BannerHost
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.ReadDwell
import studio.ui.phone.notify.ThreadReadState
import studio.ui.phone.notify.route
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.shell.FocusReporter
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneNavigator
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellNavigator
import studio.ui.phone.shell.ShellSlots
import studio.ui.phone.shell.shellLayers

/**
 * Private debug-only adapter between the REAL generic PhoneHost and the REAL shell/notification
 * implementation. The intent sink records a pair. No pretend engine, persistent store or plugin API.
 */
public class PhoneBoundaryProbe<R>(
    override val title: Map<ThreadId, AppId>,
    revealed: Map<ThreadId, List<Long>>,
    override val lex: Lexicon,
    context: (AppId, R) -> ThreadId?,
) : PhoneHost<
        Map<ThreadId, List<Long>>,
        Map<ThreadId, AppId>,
        Pair<ThreadId, Long>,
        R,
        String,
        (
            ThreadId,
            Set<Long>,
            Long,
        ) -> Unit,
    > {
    private val rows = mutableStateMapOf<ThreadId, List<Long>>().apply { putAll(revealed) }
    private val written = mutableStateListOf<Pair<ThreadId, Long>>()
    private val observed = mutableStateMapOf<ThreadId, Long>()
    private val main = Handler(Looper.getMainLooper())
    private var dwell: ReadDwell? = null
    private var visible: Set<Long> = emptySet()
    private val timer = Runnable { tick(SystemClock.uptimeMillis()) }
    private var resumed = true
    private val shell = ShellController(PhoneUiState<R>(), {}, {}, {})
    public var focused: ThreadId? by mutableStateOf(null)
        private set
    private val focus =
        FocusReporter<R, ThreadId>(context, { error("Unexpected scene") }) {
            main.removeCallbacks(timer)
            visible = emptySet()
            focused = it
            dwell = it?.let(::ReadDwell)
        }
    override val session: Map<ThreadId, List<Long>> = rows
    override val services: (ThreadId, Set<Long>, Long) -> Unit = ::display
    override val nav: PhoneNavigator<R, String> =
        ShellNavigator(::dispatch, { dispatch(PhoneAction.Back) }) {
            dispatch(PhoneAction.ShowOverlay(Overlay(it, required = false, coversContext = true)))
        }
    public val writes: List<Pair<ThreadId, Long>> get() = written.toList()
    public val counts: Map<ThreadId, Int> get() = badges().threads
    public val appTotals: Map<AppId, Int> get() = badges().apps

    override fun intent(intent: Pair<ThreadId, Long>) {
        written.add(intent)
        observed[intent.first] = intent.second
    }

    override fun cue(id: String): Unit = error("Unexpected cue")

    private fun dispatch(action: PhoneAction<R>) {
        shell.dispatch(action)
        focus.observe(shell.state, resumed)
    }

    public fun foreground(active: Boolean) {
        resumed = active
        focus.observe(shell.state, active)
    }

    public fun unlock(): Unit = dispatch(PhoneAction.Unlock)

    public fun lock(): Unit = dispatch(PhoneAction.Lock)

    public fun reveal(
        thread: ThreadId,
        seq: Long,
    ) {
        rows[thread] = rows.getValue(thread) + seq
    }

    public fun through(thread: ThreadId): Long = observed[thread] ?: Long.MIN_VALUE

    private fun badges() =
        Badges.counts(
            rows.map { (thread, data) ->
                ThreadReadState(title.getValue(thread), thread, data, through(thread))
            },
        )

    public fun tapBanner(
        thread: ThreadId,
        seq: Long,
        open: (ThreadId) -> Unit,
    ): Boolean {
        val event = Arrival(seq, thread, "Sender", "Sample")
        val selection = NoticeSelection(listOf(event), badges(), focused, shell.state.locked)
        val center = NotificationCenter<ThreadId>().advance(selection, SystemClock.uptimeMillis())
        val banner = BannerHost<ThreadId>().present(center.banner)
        val action = banner.gesture(seq, BannerGesture.TAP) as? BannerAction.Open ?: return false
        action.route(thread in title, open, nav::home) { error("Unexpected missing plugin") }
        return true
    }

    private fun display(
        thread: ThreadId,
        shown: Set<Long>,
        time: Long,
    ) {
        if (thread != focused) return
        visible = shown.toSet()
        tick(time)
    }

    private fun tick(now: Long) {
        val active = dwell ?: return
        main.removeCallbacks(timer)
        val step = active.observe(now, focused, visible, through(active.thread))
        dwell = step.state
        step.markThrough?.let { intent(active.thread to it) }
        step.state.nextDeadlineMs()?.let { main.postAtTime(timer, it) }
    }

    @Composable
    public fun render(app: @Composable (AppId, R) -> Unit) {
        val slots =
            ShellSlots<R>(
                lock = { BasicText("Locked") },
                home = { BasicText("Home") },
                app = { app(it.app, it.route) },
                scene = { error("Unexpected scene") },
                overlay = { BasicText(it.key) },
            )
        shellLayers(shell.state, slots) {
            shell.back(it)
            focus.observe(shell.state, resumed)
        }
    }
}
