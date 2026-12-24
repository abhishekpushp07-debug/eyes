package studio.app

import android.os.Looper
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import kotlinx.coroutines.Dispatchers
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** Each Robolectric test starts with a fresh frame source, including when several tests share a JVM. */
@OptIn(InternalComposeUiApi::class)
internal class ActivityFrames : TestRule {
    private val clock = BroadcastFrameClock()
    private var elapsed = Duration.ZERO

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate() {
                val factory =
                    WindowRecomposerFactory { root ->
                        root.createLifecycleAwareWindowRecomposer(Dispatchers.Main.immediate + clock)
                    }
                WindowRecomposerPolicy.withFactory(factory) { base.evaluate() }
            }
        }

    fun step() {
        val main = shadowOf(Looper.getMainLooper())
        main.idleFor(frame)
        elapsed = elapsed.plus(frame)
        Snapshot.sendApplyNotifications()
        clock.sendFrame(elapsed.toNanos())
        Snapshot.sendApplyNotifications()
        main.idle()
    }

    private companion object {
        const val FRAME_MS = 16L
        val frame: Duration = Duration.ofMillis(FRAME_MS)
    }
}
