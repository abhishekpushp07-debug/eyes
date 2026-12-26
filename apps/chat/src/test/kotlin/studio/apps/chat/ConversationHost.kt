package studio.apps.chat

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import kotlin.math.abs

private const val FRAME_MS = 16L
private const val FRAME_NS = 16_000_000L
private const val START_NS = 0L
private const val FRAMES = 4
private const val ORIGIN = 0
private const val SHADE = 40
private const val UNIT = 1f
private const val WIDTH = 360
private const val HEIGHT = 640
private const val SAVED_COMPOSE_VIEW_ID = 0x7e0121

internal data class ChatViewport(
    val width: Int = WIDTH,
    val height: Int = HEIGHT,
    val scale: Float = UNIT,
)

private class ChatClock(
    val viewport: ChatViewport,
) {
    val clock = BroadcastFrameClock()
    private var time = START_NS

    fun frame() {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
        time += FRAME_NS
        clock.sendFrame(time)
        shadowOf(Looper.getMainLooper()).idle()
    }
}

internal fun ComposeView.settleChat(frames: Int = FRAMES) {
    repeat(frames) { (tag as ChatClock).frame() }
}

/** The edge of a thin line is blended with what lies below it. */
internal fun near(
    a: Int,
    b: Int,
): Boolean = listOf(Color::red, Color::green, Color::blue).all { part -> abs(part(a) - part(b)) <= SHADE }

internal fun ComposeView.layoutChat() {
    settleChat()
    val viewport = (tag as ChatClock).viewport
    requestLayout()
    measure(
        MeasureSpec.makeMeasureSpec(viewport.width, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(viewport.height, MeasureSpec.EXACTLY),
    )
    layout(ORIGIN, ORIGIN, viewport.width, viewport.height)
    settleChat()
}

internal fun ComposeView.captureChat(): Bitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

internal fun withConversation(
    viewport: ChatViewport = ChatViewport(),
    content: @Composable () -> Unit,
    check: (ComposeView) -> Unit,
) = withRestorableConversation(viewport, null, null, content, check)

internal fun withRestorableConversation(
    viewport: ChatViewport = ChatViewport(),
    restore: Bundle? = null,
    save: Bundle? = null,
    content: @Composable () -> Unit,
    check: (ComposeView) -> Unit,
) {
    val activity = Robolectric.buildActivity(ComponentActivity::class.java)
    val mounted = if (restore == null) activity.setup() else activity.setup(restore)
    mounted.use { owner ->
        val host = ChatClock(viewport)
        val scope = CoroutineScope(Dispatchers.Main.immediate + host.clock)
        val recomposer = Recomposer(scope.coroutineContext)
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        val view = ComposeView(owner.get())
        try {
            if (restore != null || save != null) view.id = SAVED_COMPOSE_VIEW_ID
            view.tag = host
            view.setParentCompositionContext(recomposer)
            owner.get().setContentView(view, android.view.ViewGroup.LayoutParams(viewport.width, viewport.height))
            view.setContent {
                CompositionLocalProvider(LocalDensity provides Density(UNIT, viewport.scale), content = content)
            }
            view.layoutChat()
            check(view)
            if (save != null) owner.pause().saveInstanceState(save)
        } finally {
            view.disposeComposition()
            recomposer.cancel()
            scope.cancel()
        }
    }
}
