package studio.ui.testkit

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** A fresh composition per activity. No frame depends on a previous test's window lifecycle. */
public class ViewFrames {
    private val clock = BroadcastFrameClock()
    private var elapsed = START

    public fun mount(play: (ComposeView) -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            val scope =
                CoroutineScope(
                    owner
                        .get()
                        .lifecycleScope.coroutineContext
                        .minusKey(Job) + clock,
                )
            val parent = Recomposer(scope.coroutineContext)
            scope.launch { parent.runRecomposeAndApplyChanges() }
            try {
                view.setParentCompositionContext(parent)
                owner.get().setContentView(view)
                play(view)
            } finally {
                view.disposeComposition()
                parent.cancel()
                scope.cancel()
            }
        }
    }

    public fun advance(durationMs: Long) {
        val end = elapsed + durationMs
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

    private companion object {
        const val START = 0L
        const val FRAME = 16L
    }
}
