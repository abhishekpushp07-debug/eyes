package studio.benchmark

import android.content.Intent
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

/** One night of three hundred things on six threads: he goes near, runs through it, and steps back again. */
class TimelineBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Test
    fun panAndPinch() {
        val args = InstrumentationRegistry.getArguments()
        val target = requireNotNull(args.getString("timelinePackage"))
        val action = requireNotNull(args.getString("timelineAction"))
        val board = By.res("timeline_night")
        benchmark.measureRepeated(
            packageName = target,
            metrics = listOf(FrameTimingMetric()),
            iterations = ITERATIONS,
            setupBlock = {
                pressHome()
                killProcess()
                startActivityAndWait(Intent(action).setPackage(target))
                check(device.wait(Until.hasObject(board), TIMEOUT_MS))
                device.waitForIdle()
            },
        ) {
            val night = checkNotNull(device.findObject(board))
            val bounds = night.visibleBounds
            val top = bounds.top + bounds.height() / INSET
            val foot = bounds.bottom - bounds.height() / INSET
            repeat(SPREADS) { night.pinchOpen(NEARER) }
            repeat(SWEEPS) {
                check(device.swipe(bounds.centerX(), foot, bounds.centerX(), top, STEPS))
                check(device.swipe(bounds.centerX(), top, bounds.centerX(), foot, STEPS))
            }
            repeat(SPREADS) { night.pinchClose(NEARER) }
            device.waitForIdle()
        }
    }

    private companion object {
        const val ITERATIONS = 5
        const val SPREADS = 2
        const val SWEEPS = 5
        const val STEPS = 40
        const val INSET = 4
        const val NEARER = 0.6f
        const val TIMEOUT_MS = 10_000L
    }
}
