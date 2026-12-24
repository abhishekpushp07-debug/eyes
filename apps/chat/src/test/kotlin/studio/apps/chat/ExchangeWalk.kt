// Poll the virtual clock at 50 ms, stopping on the ten reveal boundaries before the first proof.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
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
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone

internal fun installedExchange(extended: Boolean = false): FlowCounts {
    val plan = ExchangePlan()
    val route = if (extended) PracticePrefix(plan) else null
    return ExchangeSlot(plan).use { slot ->
        val session = slot.open()
        try {
            ExchangeWalk(plan, slot, session, route).walk()
        } finally {
            slot.release(session)
        }
    }
}

private class ExchangeWalk(
    private val plan: ExchangePlan,
    private val slot: ExchangeSlot,
    private val session: TitleSession,
    private val route: PracticePrefix?,
) {
    private val time = slot.timer
    private val title = plan.title
    private val frame get() = session.state.value
    private val graph = InstalledChat(session, title, plan.pack)
    private val panel = route?.let { PracticePanel(session, title, plan.pack, it.page) }
    private val plugins = Plugins(ChatPlugins.forTitle(title) + exchangeApps, listOf(panel ?: ExchangeSheet))
    private val phone = PhoneInstallation(session, title, plugins, time.clock) { graph.services }
    private val expected = mutableListOf<UiCheckpoint>()
    private val observed = mutableListOf<UiCheckpoint>()
    private val accepted = linkedSetOf<Int>()
    private var waitingForFocus = 0

    fun walk(): FlowCounts {
        var result: FlowCounts? = null
        withConversation(ChatViewport(412, 915), content = {
            StudioTheme(title.manifest.phone, reduceMotion = true) {
                Box {
                    StoryPhone(phone, { null }, emit = {}, leave = {})
                    panel?.supplementalActions()
                }
            }
        }) { view ->
            val driver = SemanticDriver(view)
            while (time.nowMs < 600_000L && observed.size < plan.samples.size) {
                val current = frame
                val display = current.director
                check(current.lastRejection == null) { "Rejected action at ${current.committedInputs}" }
                when {
                    checkpoint(current) -> verify(view, current)
                    display.mode == DirectorMode.WAITING_FOCUS -> follow(view, driver)
                    display.mode == DirectorMode.IDLE -> press(view, driver, current)
                    else -> time.advance(50L)
                }
            }
            val coverage = SemanticCoverage(accepted, 0, driver.actions, time.nowMs)
            val goal = EpisodeProof(expected, plan.hash, plan.inputs.size, 97)
            val seen = EpisodeProof(observed, checkNotNull(session.debugHash()), frame.committedInputs, 97)
            result = compareOpening(goal, seen, coverage)
            System.out.appendLine("Exchange journalSize=${seen.journalSize} worldHash=${seen.worldHash}")
            if (route != null) {
                completePrefix(view, driver)
                val end = InputPrefix(frame.committedInputs, checkNotNull(session.debugHash()))
                val mounted = SemanticCoverage(accepted, 0, driver.actions, time.nowMs)
                result = compareWalk(ObservedWalk(goal, route.terminal), ObservedWalk(seen, end), mounted)
                System.out.appendLine("Episode prefix journalSize=${end.count} worldHash=${end.hash}")
            }
        }
        return checkNotNull(result)
    }

    private fun completePrefix(
        view: ComposeView,
        driver: SemanticDriver,
    ) {
        val required = checkNotNull(route).requests.size
        while (time.nowMs < 1_800_000L && frame.committedInputs < required) {
            val current = frame
            check(current.lastRejection == null) { "Rejected action at ${current.committedInputs}" }
            when (current.director.mode) {
                DirectorMode.WAITING_FOCUS -> follow(view, driver)
                DirectorMode.IDLE -> press(view, driver, current)
                else -> time.advance(50L)
            }
        }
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
        waitingForFocus++
        check(waitingForFocus <= 20) { "No notice route at ${frame.view.revealed}" }
        time.advance(500L)
        view.layoutChat()
        val screen = frame.director
        val needed = screen.nudge?.context
        val pending = screen.notices.lastOrNull { needed == null || it.context == needed } ?: return
        val label = view.noticeLabel(pending)
        if (label == null) {
            time.advance(500L)
            return
        }
        driver.tap(label)
        time.advance(0L)
        repeat(4) {
            view.layoutChat()
            time.advance(0L)
            if (routed(pending)) {
                waitingForFocus = 0
                return
            }
        }
        val kind = pending.context::class.simpleName
        val target =
            title.manifest.apps
                .singleOrNull { it.id == (pending.context as? OpContext.InApp)?.id }
                ?.kind
        error("Missing route at ${frame.view.revealed} for $kind, app=$target, mode=${frame.director.mode}")
    }

    private fun routed(pending: Notice): Boolean {
        val thread = (pending.context as? OpContext.InThread)?.id
        val app =
            (pending.context as? OpContext.InApp)?.id ?: title.cast.threads
                .single { it.id == thread }
                .host
        val navigation = frame.viewState
        return navigation.route.substringAfter('/') == app.value &&
            navigation.openThread == thread && frame.director.focus == pending.context
    }

    private fun ComposeView.noticeLabel(notice: Notice): String? {
        val sender =
            title.cast.contacts
                .firstOrNull { it.id == notice.sender }
                ?.name
        val from = title.lexicon["notice.from"] ?: "New message from {sender}"
        val threadId = (notice.context as? OpContext.InThread)?.id
        val thread = title.cast.threads.firstOrNull { it.id == threadId }
        val application = (notice.context as? OpContext.InApp)?.id
        val appTitle =
            title.manifest.apps
                .firstOrNull { it.id == application }
                ?.label
        val names = listOfNotNull(sender, thread?.title, appTitle)
        val pills = names.map { from.replace("{sender}", it) }
        return chatNodes().firstNotNullOfOrNull { node ->
            val action = node.config.getOrNull(SemanticsActions.OnClick)
            node.chatLabel()?.takeIf { label ->
                val summary = appTitle == null && notice.preview.isNotBlank() && label.contains(notice.preview)
                val arrival = names.any { label.startsWith("$it, ") }
                action != null && (summary || arrival || label in pills || label == thread?.title || label == appTitle)
            }
        }
    }

    private fun press(
        view: ComposeView,
        driver: SemanticDriver,
        current: SessionState,
    ) {
        val count = current.committedInputs
        val input = (route?.requests ?: plan.inputs)[count]
        val position = "Mounted q=${current.view.revealed} position=${count + 1}"
        System.out.appendLine("$position action=${input::class.simpleName}")
        view.layoutChat()
        when (input) {
            Input.Send -> {
                driver.tap(plan.words.text(LexKeys.LIVE_SEND))
            }

            is Input.Choose -> {
                val options = checkNotNull(current.interaction).options
                driver.tap(options.single { it.index == input.option }.label)
            }

            else -> {
                val clock = (input as? Input.Submit)?.target as? Target.Time
                if (clock != null) {
                    driver.tap(checkNotNull(current.interaction).prompt)
                    view.layoutChat()
                    clock.from
                        .format()
                        .filter(Char::isDigit)
                        .forEach { driver.tap(it.toString()) }
                    driver.tap(ExchangeSheet.CONFIRM)
                } else {
                    PracticeControls(plan, current, driver, view).press(input)
                }
            }
        }
        val committed = slot.committed(session)
        check(committed == (route?.journal ?: plan.inputs).take(count + 1)) { "Unexpected saved journal at $count" }
        check(frame.committedInputs == count + 1) { "Expected a single published commit at $count" }
        accepted.add(count + 1)
        view.layoutChat()
    }

    private fun verify(
        view: ComposeView,
        state: SessionState,
    ) {
        view.layoutChat()
        val goal = plan.checkpoint(state)
        val labels = view.visibleLabels()
        val focus = state.director.focus as OpContext.InThread
        val typing = ChatStrings(plan.words).typing in labels
        val messages = state.view.items(focus).takeLast(if (typing) 2 else 3)
        val tail =
            messages
                .map { item ->
                    check(item is Item.Bubble)
                    item.visibleMessage(labels)
                }.toMutableList()
        if (typing) tail.add(VisibleMessage(RowKind.TYPING, state.director.typing[focus]?.contact))
        val clock = checkNotNull(state.storyClock).clock
        check(clock.format() in view.chatTexts())
        val badges =
            plugins.launcher(title.manifest.apps).associate { app ->
                app.id to checkNotNull(plugins.app(app.kind)).badge(state)
            }
        val bottom = visibleControl(state, labels)
        expected.add(goal)
        observed.add(UiCheckpoint(focus.id, tail, bottom, clock, badges))
    }

    private fun visibleControl(
        state: SessionState,
        labels: List<String>,
    ): BottomKind {
        val prompt = state.interaction
        return when {
            prompt?.options?.any { it.label in labels } == true -> BottomKind.OPTIONS
            prompt?.present == Presentation.PROOF && prompt.prompt in labels -> BottomKind.PROOF
            plan.words.text(LexKeys.LIVE_SEND) in labels -> BottomKind.COMPOSER
            plan.words.text(LexKeys.LIVE_FINISH) in labels -> BottomKind.COMPOSER
            else -> error("No visible input at ${state.view.revealed}")
        }
    }

    private fun ComposeView.visibleLabels(): List<String> =
        chatNodes()
            .filter { it.boundsInRoot.height > 0 }
            .flatMap { node ->
                val descriptions = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                val texts =
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .map { it.text }
                descriptions + texts
            }

    private fun Item.Bubble.visibleMessage(labels: List<String>): VisibleMessage {
        val value =
            when (val message = body) {
                is Body.Text -> message.text
                is Body.Forward -> message.what
                is Body.Media -> message.caption.ifBlank { "PLACEHOLDER" }
                is Body.Doc -> message.name
            }
        check(labels.any { it.contains(value) }) { "Missing visible message at $seq" }
        return VisibleMessage(if (body is Body.Text) RowKind.BUBBLE else RowKind.MEDIA, from)
    }
}
