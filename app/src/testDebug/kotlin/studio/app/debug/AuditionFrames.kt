package studio.app.debug

import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import kotlinx.coroutines.Dispatchers
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import java.time.Duration

// Each screen needs its own frame source, including later mounts in the same Robolectric JVM.
@OptIn(InternalComposeUiApi::class)
internal fun withAuditionFrames(test: (ActivityController<ComponentActivity>, BroadcastFrameClock) -> Unit) {
    val clock = BroadcastFrameClock()
    val factory =
        WindowRecomposerFactory { root ->
            root.createLifecycleAwareWindowRecomposer(Dispatchers.Main.immediate + clock)
        }
    WindowRecomposerPolicy.withFactory(factory) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            test(owner, clock)
        }
    }
}

internal fun BroadcastFrameClock.auditionFrame() {
    val main = shadowOf(Looper.getMainLooper())
    main.idleFor(Duration.ofMillis(FRAME_MS))
    Snapshot.sendApplyNotifications()
    sendFrame(Duration.ofMillis(SystemClock.uptimeMillis()).toNanos())
    Snapshot.sendApplyNotifications()
    main.idle()
}

private const val FRAME_MS = 16L
