package studio.app

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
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

private const val SETTLED = 28
private const val FIRST = 1
private const val CHOICES = 82
private const val DEFINED = 90
private const val PAGES = 5
private const val DELTA = 16f
private const val MOVES = 5
private const val NO_FLAGS = 0
private const val EMPTY_COUNT = 0

@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = FrameApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
)
internal class SeasonUiSmokeTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun firstRight() = travel(false)

    @Test fun seeded() = travel(true)

    private fun travel(random: Boolean) {
        SlicePlayer(frames).use { player ->
            val plans = SeasonPlans(player.episode, random).plans
            check(plans.sumOf { it.pack.interactions.size } == DEFINED)
            player.boot()
            player.playEpisodeOne()
            val finished = mutableListOf(plans.first())
            for (plan in plans.drop(FIRST)) {
                val carry =
                    checkNotNull(
                        finished
                            .last()
                            .step.world.result,
                    ).carry
                player.tap("resume", "Continue")
                finished.add(player.playLater(plan, carry))
            }
            val answers =
                finished.sumOf { episode ->
                    episode.inputs.count { it is Input.Present || it is Input.Choose || it is Input.Act }
                }
            val pages = finished.sumOf { it.pages.size }
            check(finished.size == SEASON_LENGTH && pages == PAGES)
            if (!random) check(answers == CHOICES)
            System.out.appendLine(
                "seeded=$random choices=$answers definitions=$DEFINED pages=$pages endings=${finished.size}",
            )
        }
        SliceAudio.verifyClosed()
    }
}

private fun SlicePlayer.playLater(
    plan: SliceTwin,
    carry: Carry,
): SliceTwin {
    val pack = plan.pack
    val number = pack.header.episode
    advanceUntil("episode $number") {
        host.state.value is RootState.InTitle && host.title.value != null &&
            state.status == SessionStatus.PLAYING && state.episode.episode == number
    }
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
    System.out.appendLine("episode=$number inputs=${twin.inputs.size} listFallbacks=$lists")
    return twin
}

private fun SlicePlayer.checkSave(plan: SliceTwin) {
    val number = plan.pack.header.episode
    val store = host.graph.store(referenceId())
    val saved = checkNotNull(store.load().getOrNull())
    check(saved.season.results.size == number)
    check(
        saved.season.results
            .last()
            .flags == checkNotNull(plan.step.world.result).flags,
    )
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
            select("option", answer.label)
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
    val label = Lexicons.defaults.text(LexKeys.DECISION_SHOW_OPTIONS)
    if (nodes().none { label in it.labels() && it.action() != null }) tap("question", question)
    settle(SETTLED)
    tap("options", label)
    settle(SETTLED)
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
