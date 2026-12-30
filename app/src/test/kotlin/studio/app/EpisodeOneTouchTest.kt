package studio.app

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

private const val ARRIVAL_FRAMES = 28
private const val PRESS_FRAMES = 5
private const val FIRST_OPTION = 0
private const val NO_FLAGS = 0
private const val FINGER_ID = 0
private const val FINGER_COUNT = 1
private const val PRESSURE_DOWN = 1f
private const val PRESSURE_UP = 0f
private const val PIXEL_PRECISION = 1f

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class EpisodeOneTouchTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun lockRowToFirstAnswerThroughTheInstalledPhone() {
        SlicePlayer(frames).use { player ->
            player.boot()
            val twin = SliceTwin(player.episode.title, player.episode.pack)
            player.openFirstBubble(twin)
            while (twin.step.block == Block.NeedsSend) {
                player.awaitControl()
                check(player.state.director.ready != null)
                val send = player.title.lexicon[LexKeys.LIVE_SEND] ?: Lexicons.defaults.text(LexKeys.LIVE_SEND)
                player.commitTouch(twin, Input.Send, send)
            }
            player.awaitControl()
            val question = twin.step.block as Block.NeedsChoice
            val prompt = checkNotNull(player.state.interaction)
            check(prompt.index == question.interaction)
            val answer = Input.Choose(question.interaction, FIRST_OPTION)
            player.commitTouch(twin, answer, prompt.options.single { it.index == answer.option }.label)
        }
    }
}

private fun SlicePlayer.openFirstBubble(twin: SliceTwin) {
    val first =
        twin.step.emits
            .filterIsInstance<Emit.ItemAdded>()
            .first()
    val bubble = first.item as Item.Bubble
    val body = (bubble.body as Body.Text).text
    advanceUntil("cold lock") { state.director.locked && state.director.mode == DirectorMode.WAITING_FOCUS }
    val notice = state.director.notices.single()
    check(notice.context == first.context && notice.seq == bubble.seq && notice.sender == bubble.from)
    check(notice.preview.isNotEmpty() && body.startsWith(notice.preview))
    check(state.view.revealed == bubble.seq.dec() && state.view.items(first.context).isEmpty())
    val opens = title.lexicon["notice.opens"] ?: "opens chat"
    val preview = notice.preview.replace(Regex("[\\r\\n]+"), " ")
    touch("lock row") { node -> node.labels().any { preview in it && it.endsWith(opens) } }
    awaitBubble(first.context as OpContext.InThread, bubble, body)
}

private fun SlicePlayer.awaitBubble(
    thread: OpContext.InThread,
    bubble: Item.Bubble,
    body: String,
) {
    advanceUntil("first installed chat bubble") {
        !state.director.locked && state.director.focus == thread && state.viewState.openThread == thread.id &&
            state.view.items(thread).firstOrNull() == bubble &&
            nodes().any { node -> node.visibleAtCheckpoint() && node.labels().any { it.startsWith(body) } }
    }
}

private fun SlicePlayer.awaitControl() {
    while (true) {
        advanceUntil("opening control") {
            val screen = state.director
            screen.mode == DirectorMode.WAITING_FOCUS ||
                (screen.mode == DirectorMode.IDLE && (screen.ready != null || state.interaction != null))
        }
        if (state.director.mode == DirectorMode.IDLE) return
        openNextNotice()
    }
}

private fun SlicePlayer.openNextNotice() {
    val target =
        state.director.notices
            .single()
            .context as OpContext.InThread
    val turn = title.lexicon["notice.yourTurn"] ?: "Your turn"
    val message = title.lexicon["notice.from"] ?: "New message from {sender}"
    val prefix = message.substringBefore("{sender}")
    val suffix = message.substringAfter("{sender}", "")
    touch("next notice", includeBanner = true) { node ->
        node.config.contains(SemanticsProperties.LiveRegion) ||
            node.labels().any {
                it.startsWith("$turn, ") ||
                    (it.startsWith(prefix) && it.endsWith(suffix) && it.length > prefix.length + suffix.length)
            }
    }
    advanceUntil("notice destination") { state.director.focus == target && state.viewState.openThread == target.id }
}

private fun SlicePlayer.commitTouch(
    twin: SliceTwin,
    input: Input,
    label: String,
) {
    val count = twin.inputs.size
    val through = twin.step.world.seq
    check(state.view.revealed == through && state.committedInputs == count && session.debugHash() == twin.hash)
    touch("opening input $count") { label in it.labels() }
    advanceUntil("release $count") { state.committedInputs > count || state.lastRejection != null }
    twin.apply(input)
    settle()
    check(state.lastRejection == null && state.committedInputs == count.inc() && session.debugHash() == twin.hash)
    check(state.view.revealed in through..twin.step.world.seq)
    for ((id, thread) in twin.step.world.threads) {
        check(state.view.items(OpContext.InThread(id)) == thread.items.takeWhile { it.seq <= state.view.revealed })
    }
}

private fun List<SemanticsNode>.openingTarget(matches: (SemanticsNode) -> Boolean) =
    firstOrNull { it.visibleAtCheckpoint() && matches(it) && it.action() != null }

// Semantics locates the target. Both halves of the press travel through the activity's touch dispatcher.
private fun SlicePlayer.touch(
    stage: String,
    includeBanner: Boolean = false,
    matches: (SemanticsNode) -> Boolean,
) {
    fun target() =
        if (root === activity.window.decorView) root.sliceNodes(includeBanner).openingTarget(matches) else null
    advanceUntil(stage) { target() != null }
    settle(ARRIVAL_FRAMES)
    val point = checkNotNull(target()).boundsInWindow.center
    val down = SystemClock.uptimeMillis()
    val before = state
    val hash = session.debugHash()

    activity.sendFinger(point, down, MotionEvent.ACTION_DOWN, stage)
    settle(PRESS_FRAMES)
    check(state.director.locked == before.director.locked && state.director.focus == before.director.focus)
    check(state.committedInputs == before.committedInputs && state.lastRejection == null && session.debugHash() == hash)
    activity.sendFinger(point, down, MotionEvent.ACTION_UP, stage)
}

/** One short press through the touch dispatcher of the window. */
internal fun ComponentActivity.tapAt(
    point: Offset,
    stage: String,
    held: () -> Unit,
) {
    val down = SystemClock.uptimeMillis()
    sendFinger(point, down, MotionEvent.ACTION_DOWN, stage)
    held()
    sendFinger(point, down, MotionEvent.ACTION_UP, stage)
}

private fun ComponentActivity.sendFinger(
    point: Offset,
    down: Long,
    action: Int,
    stage: String,
) {
    val event = point.fingerEvent(down, action)
    try {
        check(dispatchTouchEvent(event)) { "Touch missed at $stage" }
    } finally {
        event.recycle()
    }
}

private fun Offset.fingerEvent(
    down: Long,
    action: Int,
): MotionEvent {
    val finger = MotionEvent.PointerProperties()
    finger.id = FINGER_ID
    finger.toolType = MotionEvent.TOOL_TYPE_FINGER
    val position = MotionEvent.PointerCoords()
    position.x = x
    position.y = y
    position.pressure = if (action == MotionEvent.ACTION_DOWN) PRESSURE_DOWN else PRESSURE_UP
    return MotionEvent.obtain(
        down,
        SystemClock.uptimeMillis(),
        action,
        FINGER_COUNT,
        arrayOf(finger),
        arrayOf(position),
        NO_FLAGS,
        NO_FLAGS,
        PIXEL_PRECISION,
        PIXEL_PRECISION,
        NO_FLAGS,
        NO_FLAGS,
        InputDevice.SOURCE_TOUCHSCREEN,
        NO_FLAGS,
    )
}

// A retained control can keep positive alpha, an enabled action and its old window bounds.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class OpeningTargetTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun onlyThePlacedControlReceivesThePressAfterAReplacement() {
        afterReplacement { candidates, hits ->
            val visible = candidates.single { it.visibleAtCheckpoint() }
            val target = checkNotNull(candidates.openingTarget { true })
            check(target.id == visible.id)
            check(hasOpeningLock(true, LABEL, listOf(target)))
            val point = target.boundsInWindow.center
            val down = SystemClock.uptimeMillis()
            sendFinger(point, down, MotionEvent.ACTION_DOWN, LABEL)
            sendFinger(point, down, MotionEvent.ACTION_UP, LABEL)
            repeat(PRESS_FRAMES) { frames.step() }
            check(hits == listOf("new"))
        }
    }

    @Test
    fun registryCountsOnlyLabelsStillOnScreen() {
        afterReplacement { candidates, _ ->
            check(candidates.registryLabels() == listOf(LABEL))
            for (node in candidates) {
                val expected = if (node.visibleAtCheckpoint()) listOf(LABEL) else emptyList()
                check(listOf(node).registryLabels() == expected)
            }
        }
    }

    @Test
    fun bannerSearchRejectsTheRetainedAndTransparentActions() {
        afterReplacement { candidates, _ ->
            val visible = candidates.single { it.visibleAtCheckpoint() }
            check(candidates.filter { it.isBannerButton() }.map { it.id } == listOf(visible.id))
        }
    }

    private fun afterReplacement(verify: ComponentActivity.(List<SemanticsNode>, List<String>) -> Unit) {
        val replace = mutableStateOf(false)
        val hits = mutableListOf<String>()
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent { replacementControls(LABEL, replace.value, hits) }
            repeat(PRESS_FRAMES) { frames.step() }
            val old = checkNotNull(view.sliceNodes().openingTarget { LABEL in it.labels() })
            replace.value = true
            repeat(PRESS_FRAMES) { frames.step() }
            val candidates = view.sliceNodes().filter { LABEL in it.labels() }
            check(candidates.size == BUTTONS)
            for (node in candidates) {
                check(node.action() != null && !node.boundsInRoot.isEmpty && !node.boundsInWindow.isEmpty)
            }
            val retained = candidates.single { it.id == old.id }
            check(!retained.layoutInfo.isPlaced && retained.computeEffectiveAlpha() > INVISIBLE)
            check(listOf(retained).openingTarget { true } == null)
            check(!hasOpeningLock(true, LABEL, listOf(retained)))
            val hidden = candidates.single { it.computeEffectiveAlpha() == INVISIBLE }
            check(hidden.layoutInfo.isPlaced && listOf(hidden).openingTarget { true } == null)
            owner.get().verify(candidates, hits)
        }
    }

    private companion object {
        const val INVISIBLE = 0f
        const val BUTTONS = 3
        const val LABEL = "Open"
    }
}
