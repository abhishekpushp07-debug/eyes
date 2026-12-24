package studio.app

import android.os.Looper
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import studio.engine.session.PackSource
import studio.platform.AssetPackSource
import studio.testkit.TestDispatchers
import java.time.Duration

/** The activity, session, and save worker share one queue. Compose frames remain lifecycle-aware. */
internal open class FrameApp : StudioApp() {
    val tasks = TestDispatchers()

    override fun createGraph(): AppGraph = TestGraph(tasks, source()).graph

    // Robolectric runs the virtual scheduler on its main looper. Real APK reads still need a worker.
    protected open fun source(): PackSource =
        AssetPackSource(this, tasks.dispatchers.copy(io = Dispatchers.IO), release = false)
}

/** Each Robolectric test starts with a fresh frame source, including when several tests share a JVM. */
@OptIn(InternalComposeUiApi::class, ExperimentalCoroutinesApi::class)
internal class ActivityFrames : TestRule {
    private val clock = BroadcastFrameClock()
    private val scheduler get() = (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler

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
                try {
                    WindowRecomposerPolicy.withFactory(factory) { base.evaluate() }
                } finally {
                    scheduler.runCurrent()
                }
            }
        }

    fun step() {
        val main = shadowOf(Looper.getMainLooper())
        val tasks = scheduler
        tasks.advanceTimeBy(FRAME_MS)
        tasks.runCurrent()
        main.idleFor(frame)
        Snapshot.sendApplyNotifications()
        clock.sendFrame(Duration.ofMillis(tasks.currentTime).toNanos())
        tasks.runCurrent()
        Snapshot.sendApplyNotifications()
        main.idle()
    }

    private companion object {
        const val FRAME_MS = 16L
        val frame: Duration = Duration.ofMillis(FRAME_MS)
    }
}
