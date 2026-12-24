package studio.ui.testkit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Shadows.shadowOf

/** The rest frame installs the normal touch collectors before the interaction is emitted. */
internal fun ComponentActivity.pressedFrame(
    config: ShotConfig,
    source: MutableInteractionSource,
    content: @Composable () -> Unit,
): Bitmap {
    val clock = BroadcastFrameClock()
    val scope = CoroutineScope(lifecycleScope.coroutineContext.minusKey(Job) + clock)
    val recomposer = Recomposer(scope.coroutineContext)
    val view = ComposeView(this)
    view.setParentCompositionContext(recomposer)
    setContentView(view)
    scope.launch(start = CoroutineStart.UNDISPATCHED) { recomposer.runRecomposeAndApplyChanges() }
    return try {
        view.setContent(content)
        view.advance(clock, FIRST, config)
        // Layout can attach effects. Drain their collectors before sending a non-replaying event.
        view.advance(clock, SECOND, config)
        val rest = view.snapshot()
        check(source.tryEmit(PressInteraction.Press(Offset.Zero)))
        view.advance(clock, THIRD, config)
        view.snapshot().also { held ->
            check(!rest.sameAs(held)) { "The press did not change the rendered control" }
        }
    } finally {
        view.disposeComposition()
        recomposer.cancel()
        scope.cancel()
    }
}

private fun ComposeView.advance(
    clock: BroadcastFrameClock,
    time: Long,
    config: ShotConfig,
) {
    val main = shadowOf(Looper.getMainLooper())
    Snapshot.sendApplyNotifications()
    main.idle()
    clock.sendFrame(time)
    Snapshot.sendApplyNotifications()
    main.idle()
    measure(
        MeasureSpec.makeMeasureSpec(config.widthDp, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(config.heightDp, MeasureSpec.EXACTLY),
    )
    layout(ORIGIN, ORIGIN, config.widthDp, config.heightDp)
}

private fun ComposeView.snapshot(): Bitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

private const val ORIGIN = 0
private const val FIRST = 16_666_667L
private const val SECOND = FIRST + FIRST
private const val THIRD = SECOND + FIRST
