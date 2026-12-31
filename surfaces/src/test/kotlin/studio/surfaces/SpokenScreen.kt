package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.audit.readAloud
import java.time.Duration

/** Re-fetch each semantics action from the latest composed frame. No pointer or model fallback. */
internal fun spokenScreen(
    content: @Composable () -> Unit,
    play: SpokenScreen.() -> Unit,
) = spokenScreen(AS_WRITTEN, ShotConfig.PhoneTall, content = content, play = play)

/** With the plain [main] an effect waits its turn, as on the phone, and a finger can come before it. */
internal fun spokenScreen(
    main: CoroutineDispatcher,
    content: @Composable () -> Unit,
    play: SpokenScreen.() -> Unit,
) = spokenScreen(AS_WRITTEN, ShotConfig.PhoneTall, main, content, play)

/** The settings of a phone make every animation [motion] times as long. Switched off there, nothing is left of it. */
internal fun spokenScreen(
    motion: Float = AS_WRITTEN,
    device: ShotConfig = ShotConfig.PhoneTall,
    main: CoroutineDispatcher = Dispatchers.Main.immediate,
    content: @Composable () -> Unit,
    play: SpokenScreen.() -> Unit,
) {
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
        val screen = ComposeView(owner.get())
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(main + clock + Scale(motion))
        val recomposer = Recomposer(scope.coroutineContext)
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        try {
            screen.setParentCompositionContext(recomposer)
            // Keep Android traversal and explicit measurement on the same viewport. A resize
            // correctly retires the previously drawn send control, even at the same story step.
            owner.get().setContentView(screen, LayoutParams(device.widthDp, device.heightDp))
            screen.setContent { StudioTheme(dark = false, reduceMotion = true, content = content) }
            SpokenScreen(screen, clock, device).play()
        } finally {
            screen.disposeComposition()
            recomposer.cancel()
            scope.cancel()
        }
    }
}

private class Scale(
    override val scaleFactor: Float,
) : MotionDurationScale

internal const val AS_WRITTEN = 1f

internal class SpokenScreen(
    private val screen: ComposeView,
    private val clock: BroadcastFrameClock,
    private val device: ShotConfig,
) {
    private var elapsed = START_MS

    fun advance(duration: Long) {
        val end = elapsed + duration
        val main = shadowOf(Looper.getMainLooper())
        while (elapsed < end) {
            val step = minOf(FRAME, end - elapsed)
            Snapshot.sendApplyNotifications()
            main.idleFor(Duration.ofMillis(step))
            elapsed += step
            clock.sendFrame(Duration.ofMillis(elapsed).toNanos())
            main.idle()
        }
    }

    /** Time goes by and nothing new is drawn, as on a slow phone. */
    fun stall(duration: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(duration))

    fun nodes(): List<SemanticsNode> = measuredNodes(SETTLE)

    /** Measure without sending even one recomposition frame. */
    fun initialNodes(): List<SemanticsNode> = measuredNodes(START_MS)

    private fun measuredNodes(settleMs: Long): List<SemanticsNode> {
        advance(settleMs)
        screen.requestLayout()
        screen.measure(
            MeasureSpec.makeMeasureSpec(device.widthDp, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(device.heightDp, MeasureSpec.EXACTLY),
        )
        screen.layout(FIRST, FIRST, device.widthDp, device.heightDp)
        advance(settleMs)
        val root = screen.getChildAt(FIRST) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    /** What the eye has of it, pixel by pixel. */
    fun picture(): Bitmap {
        val _ = initialNodes()
        return createBitmap(screen.width, screen.height).also { screen.draw(Canvas(it)) }
    }

    /** What the phone's own reader finds, in no order. */
    fun readAloud(): List<String> {
        val _ = nodes()
        return screen.readAloud()
    }

    /** What stands on the screen and no blind player ever hears of. */
    fun unheard(): List<String> {
        val seen = nodes().filterNot { it.boundsInRoot.isEmpty }.map { it.description.ifEmpty { it.label } }
        return seen.filter(String::isNotEmpty) - screen.readAloud().toSet()
    }

    /** What he sees now. The semantics do not tell whether anything is drawn. */
    fun drawn(): Bitmap {
        nodes()
        val seen = Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888)
        return seen.also { screen.draw(Canvas(it)) }
    }

    fun back() = (screen.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()

    fun pick(label: String) {
        val options = nodes().filter { it.clickable }
        checkNotNull(options.singleOrNull { it.label == label }) {
            "Expected a single button '$label', found ${options.map { it.label }}"
        }.activate()
    }

    /** A finger that is put down and lifted again. */
    fun touch(at: Offset) {
        val start = SystemClock.uptimeMillis()
        for (type in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(start, start + FRAME, type, at.x, at.y, FIRST)
            screen.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    fun custom(label: String) {
        val actions = nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        check(actions.single { it.label == label }.action())
    }

    fun sign() {
        val action = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnLongClick)?.action }.single()
        check(action())
        advance(SIGN)
    }

    /** A finger comes down on the first point, rests, goes to the others and lifts at the last. */
    fun touch(
        points: List<Offset>,
        restMs: Long = FRAME,
    ) {
        nodes()
        val start = SystemClock.uptimeMillis()
        send(start, MotionEvent.ACTION_DOWN, points.first())
        advance(restMs)
        for (point in points.drop(ONE)) {
            send(start, MotionEvent.ACTION_MOVE, point)
            advance(FRAME)
        }
        send(start, MotionEvent.ACTION_UP, points.last())
        advance(FRAME)
    }

    /** The phone goes into his pocket, or another app comes: what Android ends afterwards, it has stopped first. */
    fun putAway() {
        ((screen.context as ComponentActivity).lifecycle as LifecycleRegistry).currentState = Lifecycle.State.CREATED
        advance(FRAME)
    }

    /** A finger rests on the glass while something else happens. */
    fun resting(
        at: Offset,
        meanwhile: () -> Unit,
    ) {
        val start = SystemClock.uptimeMillis()
        send(start, MotionEvent.ACTION_DOWN, at)
        meanwhile()
        send(start, MotionEvent.ACTION_UP, at)
        advance(FRAME)
    }

    private fun send(
        start: Long,
        action: Int,
        point: Offset,
    ) {
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, point.x, point.y, FIRST)
        screen.dispatchTouchEvent(event)
        event.recycle()
    }

    private companion object {
        const val START_MS = 0L
        const val FIRST = 0
        const val FRAME = 16L
        const val SETTLE = 48L
        const val SIGN = 700L
    }
}

internal val SemanticsNode.description: String
    get() = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

internal val SemanticsNode.label: String
    get() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

internal val SemanticsNode.clickable: Boolean
    get() = config.getOrNull(SemanticsActions.OnClick)?.action != null

internal fun SemanticsNode.activate() {
    check(config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true)
}
