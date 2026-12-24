// Script indices, the bot seed and virtual delays are fixed test inputs.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.kernel.ContentHash
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.Policy
import studio.sim.SessionAttention
import studio.sim.SessionBot
import studio.sim.SessionFrame
import studio.sim.Stop
import studio.ui.kit.StudioTheme
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.ReadDwell
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.statusBar
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class E1OpeningUiTest {
    @Test
    fun sixMountedCheckpointsAndSessionHash() {
        val plan = OpeningPlan()
        OpeningSlot(plan).use { slot ->
            val session = slot.open()
            OpeningRoutes(session, plan.title).use { navigation ->
                val phone = OpeningBot(plan, session, slot, navigation)
                withShell({ StudioTheme(dark = true) { phone.content() } }) { view -> phone.run(view) }
            }
            val before = session.state.value
            check(before.readThrough.isNotEmpty())
            slot.release(session)
            val reopened = slot.open()
            val after = reopened.state.value
            check(before.readThrough == after.readThrough && after.readThrough == after.viewState.readThrough)
            check(before.director.revealed == after.director.revealed)
            check(reopened.debugHash() == plan.world.hex)
            slot.release(reopened)
        }
    }
}

private class OpeningBot(
    private val plan: OpeningPlan,
    private val session: TitleSession,
    private val slot: OpeningSlot,
    private val navigation: OpeningRoutes,
) {
    private val timer = slot.timer
    private val notices = OpeningNotices(session, plan.title, timer.clock, timer.scope)
    private val state get() = session.state.value
    private val profile = StatusProfile("Phone", 90, plan.first)
    private val expected = mutableListOf<OpeningCheckpoint<Ctx>>()
    private val actual = mutableListOf<OpeningCheckpoint<Ctx>>()
    private val marks = mutableMapOf<ThreadId, Int>()
    private var dwell: ReadDwell? = null
    private val inputs = mutableListOf<Input>()
    private var routes = 0
    private var homes = 0
    private var wentHome = false
    private var reads = 0
    private var lastPaint = -1
    private var positiveChecks = 0
    private lateinit var view: ComposeView

    @Composable
    fun content() {
        val current by session.state.collectAsState()
        Box {
            Column {
                val time = current.storyClock ?: current.view.nextTimed ?: plan.first
                statusBar(rememberUpdatedState(time), profile, TextStyle.Default, {}) {}
                current.director.focus?.let {
                    BasicText(
                        current.view
                            .items(it)
                            .size
                            .toString(),
                    )
                }
                if (current.director.ready != null) action("send", Input.Send)
                current.interaction?.let { prompt ->
                    prompt.options.filterNot { it.tried }.forEach {
                        action("option-${it.index}", Input.Choose(prompt.index, it.index))
                    }
                }
            }
            navigation.content()
            notices.content(navigation::open)
        }
    }

    @Composable
    private fun action(
        name: String,
        input: Input,
    ) {
        val handle =
            Modifier
                .clickable {
                    inputs += input
                    navigation.intent(Intent.Play(input))
                }.semantics { contentDescription = name }
        BasicText(name, handle)
    }

    fun run(host: ComposeView) {
        view = host
        notices.waitOnColdLock(timer::advance)
        val bot = SessionBot<Ctx, Input>(::frame, ::advance, ::tap, ::tap, ::play)
        val result = bot.run(Policy { moves, _, _ -> moves.first() }, Rng(4L), 64)
        check(result.stop == Stop.ENDED) { "Stopped after ${result.actions} actions at prefix ${result.revealed}" }
        check(state.view.revealed == plan.stop)
        check(positiveChecks > 0)
        check(routes == plan.routes.size)
        slot.flush(session)
        check(inputs == plan.journal.inputs && inputs.size == state.committedInputs)
        val engine = OpeningTrace(expected, plan.world)
        val ui = OpeningTrace(actual, ContentHash(checkNotNull(session.debugHash())))
        OpeningComparison.compare(engine, ui)
        val sends = inputs.count { it == Input.Send }
        check(routes == 6 && sends == 2 && inputs.size - sends == 2)
        System.out.appendLine("Opening · ${actual.size} checks, $routes notices, $homes home visits, $reads read marks")
    }

    private fun frame(): SessionFrame<Ctx, Input> {
        val director = state.director
        check(state.lastRejection == null) { "Rejected after ${inputs.size} controls" }
        val terminal = Stop.ENDED.takeIf { state.view.revealed >= plan.stop }
        val visible = listOfNotNull(notices.visible())
        val attention = SessionAttention(director.locked, visible, director.focus)
        val active = director.mode == DirectorMode.IDLE && director.gate == null
        val ready = Input.Send.takeIf { active && director.ready != null }
        val prompt = state.interaction.takeIf { active }
        val options: List<Move<Input>> =
            prompt
                ?.options
                ?.filterNot { it.tried }
                ?.map {
                    Move<Input>(Input.Choose(prompt.index, it.index), MoveKind.CHOOSE)
                }.orEmpty()
        return SessionFrame(state.view.revealed, attention, ready, options, terminal)
    }

    private fun advance(ms: Long) {
        var remaining = ms
        do {
            val elapsed = remaining.coerceAtMost(50L)
            timer.advance(elapsed)
            remaining -= elapsed
            markVisible()
        } while (remaining > 0L && state.view.revealed < plan.stop)
    }

    private fun markVisible() {
        val ctx = state.director.focus as? OpContext.InThread ?: return
        if (lastPaint != state.view.revealed) {
            view.settleShell()
            check(
                state.view
                    .items(ctx)
                    .size
                    .toString() in view.shellText(),
            )
            lastPaint = state.view.revealed
            checkBadges(lastPaint)
        }
        val active = dwell?.takeIf { it.thread == ctx.id } ?: ReadDwell(ctx.id)
        val visible =
            state.view
                .items(ctx)
                .filter { it.seq > 0 }
                .map { it.seq.toLong() }
                .toSet()
        val through = marks[ctx.id] ?: 0
        val next = active.observe(timer.nowMs, ctx.id, visible, through.toLong())
        dwell = next.state
        val mark = next.markThrough?.toInt() ?: return
        navigation.intent(Intent.View(ctx.id, mark, state.playback))
        timer.advance(0L)
        check(state.readThrough[ctx.id] == mark)
        marks[ctx.id] = mark
        checkBadges(state.view.revealed)
        reads++
    }

    private fun checkBadges(through: Int) {
        val expected = plan.unread(through, marks)
        check(expected == notices.badges().filterValues { it > 0 }) { "Badge mismatch at prefix $through" }
        if (expected.isNotEmpty()) positiveChecks++
        val byApp =
            expected.entries.groupBy { plan.hosts.getValue(it.key) }.mapValues {
                it.value.sumOf { pair ->
                    pair.value
                }
            }
        check(byApp == notices.appBadges().filterValues { it > 0 }) { "App badge mismatch at prefix $through" }
    }

    private fun click(label: String) {
        view.settleShell()
        val node = view.shellNodes().singleOrNull { it.noticeDescription() == label }
        checkNotNull(node) { "No visible action at prefix ${state.view.revealed}" }
        check(node.config[SemanticsActions.OnClick].action?.invoke() == true)
        view.settleShell()
        timer.advance(0L)
        view.settleShell()
    }

    private fun play(input: Input) {
        val name = if (input is Input.Choose) "option-${input.option}" else "send"
        click(name)
        slot.flush(session)
        check(inputs.last() == input && state.committedInputs == inputs.size) { "Uncommitted input at ${inputs.size}" }
    }

    private fun tap(context: Ctx?) {
        if (context == null) {
            view.settleShell()
            val tap =
                view
                    .shellNodes()
                    .mapNotNull { it.config.getOrNull(SemanticsActions.OnClick) }
                    .single { it.label == "opening-home" }
            check(tap.action?.invoke() == true)
            view.settleShell()
            timer.advance(0L)
            check(state.director.focus == null && navigation.visible() == null)
            homes++
            wentHome = true
            return
        }
        val label = checkNotNull(notices.label(context))
        val seq =
            state.director.notices
                .last { it.context == context }
                .seq
        val route = plan.routes[routes]
        check(context == route.row.context && seq == route.source) { "Out of order at notice $routes" }
        checkpoint(route)
        click(label)
        timer.advance(0L)
        view.settleShell()
        check(state.director.focus == context && navigation.visible() == context) { "Focus failed at route $routes" }
        routes++
        wentHome = false
        check(notices.lockRows().isEmpty() && notices.banner()?.context != context)
    }

    private fun checkpoint(route: OpeningRoute) {
        view.settleShell()
        val row = route.row
        val onLock = routes == 0
        val locked = if (onLock) listOf(NoticeGroup(row, 1)) else emptyList()
        val through = state.view.revealed
        check(through == route.through)
        val minute = plan.minute(through)
        val badges = plan.unread(through, marks)
        val prior = plan.routes.getOrNull(routes - 1)?.row?.context
        val expectedFocus = prior.takeUnless { wentHome }
        expected += OpeningCheckpoint(expectedFocus, locked, row.takeUnless { onLock }, badges, minute.clock)
        val text = view.shellText()
        val now = state.storyClock ?: state.view.nextTimed ?: error("No visible time")
        check(now.clock.format() in text)
        val labels = view.shellNodes().mapNotNull { it.noticeDescription() }.filter { it.startsWith("notice-") }
        check(labels == listOf("notice-${row.seq}")) { "Mounted row at checkpoint ${actual.size}" }
        val actualBadges = notices.badges().filterValues { it > 0 }
        checkBadges(through)
        actual += OpeningCheckpoint(state.director.focus, notices.lockRows(), notices.banner(), actualBadges, now.clock)
    }
}
