package studio.app

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import java.util.concurrent.TimeUnit

private const val SETTLED = 28
private const val SINGLE_FRAME = 1
private const val FIRST = 1
private const val DEFINED = 90
private const val SEEDED_SUBMISSIONS = 108
private const val PAGES = 5
private const val DELTA = 16f
private const val MOVES = 5
private const val NO_FLAGS = 0
private const val EMPTY_COUNT = 0

@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = SeasonFrameApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
)
internal class SeasonUiSmokeTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun firstRight() = frames.travel(SeasonPath.FIRST_RIGHT)

    @Test fun seeded() = frames.travel(SeasonPath.SEEDED)
}

@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = SeasonFrameApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
)
internal class SeasonBranchesTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun cue() = frames.travel(SeasonPath.CUE)

    @Test fun unsigned() = frames.travel(SeasonPath.UNSIGNED)

    @Test fun switchMissed() = frames.travel(SeasonPath.SWITCH_MISSED)
}

private fun ActivityFrames.travel(path: SeasonPath) {
    val hashes = seasonHashes()
    SlicePlayer(this).use { player ->
        val plans = SeasonPlans(player.episode, path).plans
        val finished = mutableListOf(player.playEpisodeOne(path.opening) { checkKinds() })
        player.checkSave(plans.first())
        for (plan in plans.drop(FIRST)) {
            val previous = finished.last()
            finished.add(player.playLater(plan, checkNotNull(previous.step.world.result).carry))
        }
        check(finished.sumOf { it.pack.interactions.size } == DEFINED)
        val submissions =
            finished.sumOf { episode ->
                episode.inputs.count { it is Input.Present || it is Input.Choose || it is Input.Act }
            }
        val pages = finished.sumOf { it.pages.size }
        check(finished.size == SEASON_LENGTH && pages == PAGES)
        val coverage = finished.map { it.coverage(path) }
        val answered = coverage.sumOf { it.answered }
        val random = path == SeasonPath.SEEDED
        val expectedSubmissions = if (random) SEEDED_SUBMISSIONS else answered
        check(submissions == expectedSubmissions) { "Expected $expectedSubmissions submissions, got $submissions" }
        reportSettlements(path, finished, hashes)
        (player.activity.application as SeasonFrameApp).reportRenderedFallbacks()
        for ((episode, _, unseen, recordedUnsettled) in coverage) {
            System.out.appendLine("episode=$episode unseen=$unseen recordedUnsettled=$recordedUnsettled")
        }
        System.out.appendLine(
            "seeded=$random choices=$answered submissions=$submissions definitions=$DEFINED " +
                "skipped=${DEFINED - answered} pages=$pages endings=${finished.size}",
        )
    }
    SliceAudio.verifyClosed()
}

private fun SlicePlayer.nextEpisodeButton() =
    nodes().firstOrNull { !it.boundsInRoot.isEmpty && "Continue" in it.labels() && it.action() != null }

private fun SlicePlayer.openNextEpisode(number: Int) {
    advanceUntil("episode list") { activity.shows("Episodes") && nextEpisodeButton() != null }
    val clock = host.graph.clock
    val virtualStart = clock.monotonicMs()
    val started = System.nanoTime()
    press("resume", checkNotNull(nextEpisodeButton()))
    advanceUntil("episode $number") {
        // The real asset worker must get the same time as the session's virtual save and launch deadlines.
        val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
        val ahead = clock.monotonicMs() - virtualStart - elapsed
        val screen = host.state.value
        if (screen is RootState.Booting) TimeUnit.MILLISECONDS.sleep(ahead)
        if (screen is RootState.Hub && screen.failedTitle != null) {
            val failure = BootResult.Failure.entries.firstOrNull { it.message == screen.message }
            error("Episode $number failed to open ($failure)")
        }
        screen is RootState.InTitle && host.title.value != null &&
            state.status == SessionStatus.PLAYING && state.episode.episode == number
    }
}

private fun SlicePlayer.playLater(
    plan: SliceTwin,
    carry: Carry,
): SliceTwin {
    val pack = plan.pack
    val number = pack.header.episode
    openNextEpisode(number)
    val twin = SliceTwin(title, pack, carry)
    val lists = sortedMapOf<String, Int>()
    plan.inputs.forEachIndexed { index, input ->
        reachDecision()
        settle(SETTLED)
        check(state.committedInputs == index)
        laterAction(pack, input)?.let { kind -> lists[kind] = lists.getOrDefault(kind, EMPTY_COUNT).inc() }
        advanceUntil("commit $index") { state.committedInputs > index || state.lastRejection != null }
        check(state.lastRejection == null && state.committedInputs == index.inc())
        twin.apply(input)
        check(twin.hash == session.debugHash()) { "Mismatch in episode $number at input $index" }
        settle(SETTLED)
    }
    reachDecision()
    check(twin.done && state.status == SessionStatus.EPISODE_ENDED && state.view.ended)
    check(state.director.ending?.text == (pack.ops.last() as Op.Lock).text)
    check(session.debugHash() == plan.hash)
    checkKinds()
    finishEpisode()
    checkSave(plan)
    System.out.appendLine("episode=$number inputs=${twin.inputs.size} toolListSelections=$lists")
    return twin
}

private fun SlicePlayer.checkSave(plan: SliceTwin) {
    val number = plan.pack.header.episode
    val store = host.graph.store(referenceId())
    val saved = checkNotNull(store.load().getOrNull())
    check(saved.season.results.size == number)
    val recorded = saved.season.results.last()
    val expected = checkNotNull(plan.step.world.result)
    check(recorded.flags == expected.flags)
    check(recorded.attempts == expected.attempts) { "Episode $number saved attempts differ from the engine" }
}

private fun SlicePlayer.laterAction(
    pack: EpisodePack,
    input: Input,
): String? {
    when (input) {
        is Input.Present -> {
            proof(pack, input.pin) { swipeToReply(it) }
        }

        is Input.Choose -> {
            return chooseLater(input)
        }

        else -> {
            act(pack, input)
        }
    }
    return null
}

private fun SlicePlayer.chooseLater(input: Input.Choose): String? {
    val prompt = checkNotNull(state.interaction)
    check(prompt.index == input.interaction)
    val answer = prompt.options.single { it.index == input.option && !it.tried }
    val tool = prompt.present == Presentation.TOOL
    if (tool && nodes().none { answer.label in it.labels() && it.action() != null }) {
        showOptions(prompt.prompt)
    }
    if (prompt.present == Presentation.REPLY) {
        (prompt.context as? OpContext.InThread)?.let { chat(it.id) }
    }
    val row = awaitSeasonOption(answer.label, ::nodes, ::optionProgress) { settle(SINGLE_FRAME) }
    press("option", row)
    if (tool) return prompt.tool ?: "card"
    return null
}

private fun SlicePlayer.optionProgress(): String {
    val frame = state
    val prompt = frame.interaction
    val focused = frame.director.focus == prompt?.context
    val tried = prompt?.options?.count { it.tried }
    return "Episode ${frame.episode.episode} input ${frame.committedInputs} question ${prompt?.index} " +
        "kind=${prompt?.present} tried=$tried focused=$focused mode=${frame.director.mode}"
}

private fun SlicePlayer.showOptions(question: String) {
    val dismiss = nodes().firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.Dismiss)?.action }
    if (dismiss != null) {
        check(dismiss())
        settle(SETTLED)
    }
    val key = LexKeys.DECISION_SHOW_OPTIONS
    val label = title.lexicon[key] ?: Lexicons.defaults.text(key)
    if (nodes().none { label in it.labels() && it.action() != null }) expandQuestion(question)
    settle(SETTLED)
    tap("options", label)
    settle(SETTLED)
}

// The chat strip and pinned tool repeat the question. Only the bar expands the answer controls.
private fun SlicePlayer.expandQuestion(question: String) {
    fun bar() =
        nodes().firstOrNull { node ->
            !node.boundsInRoot.isEmpty &&
                question in node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() &&
                node.config.getOrNull(SemanticsActions.OnClick)?.action != null
        }
    advanceUntil("question bar") { bar() != null }
    press("question", checkNotNull(bar()))
}

private fun SlicePlayer.swipeToReply(node: SemanticsNode) {
    val anchor = checkNotNull(state.interaction?.anchor)
    val message = state.view.items(OpContext.InThread(anchor.thread)).single { it.seq == anchor.seq } as Item.Bubble
    val own = title.cast.contacts.single { it.kind == ContactKind.ME }
    val direction = if (message.from == own.id) -DELTA else DELTA
    val start = node.boundsInWindow.center
    val down = SystemClock.uptimeMillis()

    fun touch(
        action: Int,
        x: Float,
    ) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, start.y, NO_FLAGS)
        try {
            check(activity.dispatchTouchEvent(event))
        } finally {
            event.recycle()
        }
        settle(FIRST)
    }
    touch(MotionEvent.ACTION_DOWN, start.x)
    for (step in FIRST..MOVES) touch(MotionEvent.ACTION_MOVE, start.x + direction * step)
    touch(MotionEvent.ACTION_UP, start.x + direction * MOVES)
}
