// Poll the virtual clock at 50 ms, stopping on the ten reveal boundaries before the first proof.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.timeline.RowKind
import studio.engine.director.DirectorMode
import studio.engine.director.Notice
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone

internal fun installedExchange(): FlowCounts {
    val plan = ExchangePlan()
    return ExchangeSlot(plan).use { slot ->
        val session = slot.open()
        try {
            ExchangeWalk(plan, slot, session).walk()
        } finally {
            slot.release(session)
        }
    }
}

/** The only placeholder in the route. Choices come from the current revealed interaction. */
private object Choices : SurfacePlugin {
    override val kind = "card"

    @Composable
    @Suppress("ktlint:standard:function-naming")
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        Column {
            request.interaction.options.forEach { option ->
                BasicText(option.label, Modifier.clickable(enabled = !option.tried) { host.choose(option.index) })
            }
        }
    }
}

private class ExchangeWalk(
    private val plan: ExchangePlan,
    private val slot: ExchangeSlot,
    private val session: TitleSession,
) {
    private val time = slot.timer
    private val title = plan.title
    private val frame get() = session.state.value
    private val graph = InstalledChat(session, title, plan.pack)
    private val plugins = Plugins(ChatPlugins.forTitle(title), listOf(Choices))
    private val phone = PhoneInstallation(session, title, plugins, time.clock) { graph.services }
    private val expected = mutableListOf<UiCheckpoint>()
    private val observed = mutableListOf<UiCheckpoint>()
    private val accepted = linkedSetOf<Int>()

    fun walk(): FlowCounts {
        var result: FlowCounts? = null
        withConversation(ChatViewport(412, 915), content = {
            StudioTheme(title.manifest.phone, reduceMotion = true) { StoryPhone(phone, null, {}) {} }
        }) { view ->
            val driver = SemanticDriver(view)
            while (time.nowMs < 600_000L && observed.size < plan.samples.size) {
                val current = frame
                val display = current.director
                check(current.lastRejection == null) { "Rejected action at ${current.committedInputs}" }
                when {
                    display.mode == DirectorMode.WAITING_FOCUS -> follow(view, driver)
                    checkpoint(current) -> verify(view, current)
                    display.mode == DirectorMode.IDLE -> press(view, driver, current)
                    else -> time.advance(50L)
                }
            }
            val coverage = SemanticCoverage(accepted, 0, driver.actions, time.nowMs)
            val goal = EpisodeProof(expected, plan.hash, plan.inputs.size, 97)
            val seen = EpisodeProof(observed, checkNotNull(session.debugHash()), frame.committedInputs, 97)
            result = compareOpening(goal, seen, coverage)
        }
        return checkNotNull(result)
    }

    private fun checkpoint(state: SessionState): Boolean {
        val q = state.view.revealed
        val target = plan.samples.elementAtOrNull(observed.size)
        if (q != target || state.director.focus !is OpContext.InThread) return false
        return (q != 42 && q != 62) || state.director.mode == DirectorMode.IDLE
    }

    private fun follow(
        view: ComposeView,
        driver: SemanticDriver,
    ) {
        time.advance(500L)
        view.layoutChat()
        val pending = frame.director.notices.lastOrNull() ?: return
        val label = view.noticeLabel(pending)
        if (label == null) {
            time.advance(500L)
            return
        }
        driver.tap(label)
        time.advance(0L)
        view.layoutChat()
    }

    private fun ComposeView.noticeLabel(notice: Notice): String? {
        val sender =
            title.cast.contacts
                .firstOrNull { it.id == notice.sender }
                ?.name
        val from = title.lexicon["notice.from"] ?: "New message from {sender}"
        val pill = sender?.let { from.replace("{sender}", it) }
        return chatNodes().firstNotNullOfOrNull { node ->
            val action = node.config.getOrNull(SemanticsActions.OnClick)
            node.chatLabel()?.takeIf { action != null && (it.contains(notice.preview) || it == pill) }
        }
    }

    private fun press(
        view: ComposeView,
        driver: SemanticDriver,
        current: SessionState,
    ) {
        val count = current.committedInputs
        val input = plan.inputs.getOrNull(count) ?: error("Reached first proof after ${observed.size} checkpoints")
        val label =
            when (input) {
                Input.Send -> plan.words.text(LexKeys.LIVE_SEND)
                is Input.Choose -> checkNotNull(current.interaction).options.single { it.index == input.option }.label
                else -> error("Unexpected input at ${current.committedInputs}")
            }
        view.layoutChat()
        driver.tap(label)
        time.advance(0L)
        check(frame.committedInputs == count + 1) { "Expected a single commit at $count" }
        accepted.add(count + 1)
        view.layoutChat()
    }

    private fun verify(
        view: ComposeView,
        state: SessionState,
    ) {
        view.layoutChat()
        val goal = plan.checkpoint(state)
        val labels = view.chatNodes().filter { it.boundsInRoot.height > 0 }.mapNotNull { it.chatLabel() }
        val focus = state.director.focus as OpContext.InThread
        val typing = ChatStrings(plan.words).typing in labels
        val messages = state.view.items(focus).takeLast(if (typing) 2 else 3)
        val tail =
            messages
                .map { item ->
                    check(item is Item.Bubble)
                    val body = (item.body as Body.Text).text
                    check(labels.any { it.contains(body) }) { "Missing message at ${state.view.revealed}" }
                    VisibleMessage(RowKind.BUBBLE, item.from)
                }.toMutableList()
        if (typing) tail.add(VisibleMessage(RowKind.TYPING, state.director.typing[focus]?.contact))
        val clock = checkNotNull(state.storyClock).clock
        check(clock.format() in view.chatTexts())
        val badges =
            plugins.launcher(title.manifest.apps).associate { app ->
                app.id to checkNotNull(plugins.app(app.kind)).badge(state)
            }
        val bottom =
            when {
                plan.words.text(LexKeys.LIVE_SEND) in labels -> BottomKind.COMPOSER
                plan.words.text(LexKeys.LIVE_FINISH) in labels -> BottomKind.COMPOSER
                state.interaction?.options?.any { it.label in labels } == true -> BottomKind.OPTIONS
                else -> error("No visible input at ${state.view.revealed}")
            }
        expected.add(goal)
        observed.add(UiCheckpoint(focus.id, tail, bottom, clock, badges))
    }
}
