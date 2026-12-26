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
import studio.engine.world.AttemptState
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
private const val FIRST = 1
private const val DEFINED = 90
private const val SEEDED_SUBMISSIONS = 108
private const val PAGES = 5
private const val DELTA = 16f
private const val MOVES = 5
private const val NO_FLAGS = 0
private const val EMPTY_COUNT = 0

// The first-right flags bypass these zero-based questions. Other branches exercise them.
private const val E1_REPLY = 15
private const val E3_REPLY = 7
private const val E5_FIRST = 9
private const val E5_LAST = 14
private val skipped =
    listOf(setOf(E1_REPLY), emptySet(), setOf(E3_REPLY), emptySet(), (E5_FIRST..E5_LAST).toSet(), emptySet())

// Seed 2503 follows BEST in Episode 1. Its skipped question IDs differ in Episodes 5 and 6.
// These are zero-based fixture IDs, independent of the recorded attempts in the mounted run.
private const val CHANGED_EPISODES = 2
private const val E5_PAIR_START = 5
private const val E5_PAIR_END = 6
private const val E5_BEFORE_BRANCH = 8
private const val E5_LATE = 12
private const val E6_SEED_SKIP = 11
private val seededSkips =
    skipped.dropLast(CHANGED_EPISODES) +
        listOf(setOf(E5_PAIR_START, E5_PAIR_END, E5_BEFORE_BRANCH, E5_FIRST, E5_LATE, E5_LAST), setOf(E6_SEED_SKIP))

@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = SeasonFrameApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
)
internal class SeasonUiSmokeTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun firstRight() = travel(false)

    @Test fun seeded() = travel(true)

    private fun travel(random: Boolean) {
        SlicePlayer(frames).use { player ->
            val plans = SeasonPlans(player.episode, random).plans
            val finished = mutableListOf(player.playEpisodeOne { checkKinds() })
            player.checkSave(plans.first())
            for (plan in plans.drop(FIRST)) {
                val carry =
                    checkNotNull(
                        finished
                            .last()
                            .step.world.result,
                    ).carry
                finished.add(player.playLater(plan, carry))
            }
            check(finished.sumOf { it.pack.interactions.size } == DEFINED)
            val submissions =
                finished.sumOf { episode ->
                    episode.inputs.count { it is Input.Present || it is Input.Choose || it is Input.Act }
                }
            val pages = finished.sumOf { it.pages.size }
            check(finished.size == SEASON_LENGTH && pages == PAGES)
            val answered = finished.sumOf { it.answered(random) }
            val expectedSubmissions = if (random) SEEDED_SUBMISSIONS else answered
            check(submissions == expectedSubmissions) { "Expected $expectedSubmissions submissions, got $submissions" }
            (player.activity.application as SeasonFrameApp).reportRenderedFallbacks()
            System.out.appendLine(
                "seeded=$random choices=$answered submissions=$submissions definitions=$DEFINED " +
                    "skipped=${DEFINED - answered} pages=$pages endings=${finished.size}",
            )
        }
        SliceAudio.verifyClosed()
    }
}

private fun SliceTwin.answered(random: Boolean): Int {
    val number = pack.header.episode
    val resolved =
        checkNotNull(step.world.result)
            .attempts
            .filter { it.state == AttemptState.RESOLVED && it.settled != null }
            .map { it.index }
            .toSet()
    val omissions = if (random) seededSkips else skipped
    val expected = pack.interactions.indices.toSet() - omissions[number.dec()]
    check(resolved == expected) { "Episode $number expected=$expected resolved=$resolved" }
    return resolved.size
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
            val row =
                try {
                    awaitSeasonOption(answer.label, ::nodes) { settle(1) }
                } catch (failure: IllegalStateException) {
                    val tried = prompt.options.count { it.tried }
                    val focused = state.director.focus == prompt.context
                    error(
                        "Episode ${pack.header.episode}, input ${state.committedInputs}, question ${prompt.index}, " +
                            "kind=${prompt.present} tried=$tried focused=$focused mode=${state.director.mode}. ${failure.message}",
                    )
                }
            press("option", row)
            if (tool) return prompt.tool ?: "card"
        }

        else -> {
            act(pack, input)
        }
    }
    return null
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
