package studio.render.fx.watch

import android.view.Window
import androidx.metrics.performance.FrameData
import androidx.metrics.performance.FrameDataApi31
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState

/** On API 26+ JankStats delivers window metrics on its own FrameMetrics handler thread. */
public class WindowFrames(
    window: Window,
    private val watch: FrameWatch,
) : AutoCloseable {
    private val decor = window.decorView

    @Volatile
    private var current = FrameTag("startup", null)
    private val source = JankStats.createAndTrack(window, ::record)
    private val states = PerformanceMetricsState.getHolderForHierarchy(decor)

    public fun navigate(tag: FrameTag) {
        current = tag
        states.state?.putState(SCREEN, tag.screen)
        if (tag.surface == null) {
            states.state?.removeState(SURFACE)
        } else {
            states.state?.putState(SURFACE, tag.surface)
        }
    }

    private fun record(frame: FrameData) {
        val hz = decor.display?.refreshRate?.takeIf { it > ZERO } ?: DEFAULT_HZ
        val duration = (frame as? FrameDataApi31)?.frameDurationTotalNanos ?: frame.frameDurationUiNanos
        val screen = frame.states.lastOrNull { it.key == SCREEN }?.value
        val surface = frame.states.lastOrNull { it.key == SURFACE }?.value
        val active = current
        val tag =
            if (screen == null ||
                (screen == active.screen && surface == active.surface)
            ) {
                active
            } else {
                FrameTag(screen, surface)
            }
        watch.record(tag, frame.frameStartNanos / NS_PER_MS, duration, (NS_PER_SECOND / hz).toLong())
    }

    override fun close() {
        source.isTrackingEnabled = false
        states.state?.removeState(SCREEN)
        states.state?.removeState(SURFACE)
    }

    private companion object {
        const val SCREEN = "Screen"
        const val SURFACE = "Surface"
        const val ZERO = 0f
        const val DEFAULT_HZ = 60f
        const val NS_PER_MS = 1_000_000L
        const val NS_PER_SECOND = 1_000_000_000L
    }
}
