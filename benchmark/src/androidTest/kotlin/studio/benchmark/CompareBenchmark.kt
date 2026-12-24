package studio.benchmark

import android.content.Intent
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

class CompareBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Test
    fun divider() {
        val args = InstrumentationRegistry.getArguments()
        val target = requireNotNull(args.getString("comparePackage"))
        val action = requireNotNull(args.getString("compareAction"))
        val frame = By.res("compare_frame")
        val earlier = By.res("compare_earlier")
        benchmark.measureRepeated(
            packageName = target,
            metrics = listOf(FrameTimingMetric()),
            iterations = ITERATIONS,
            setupBlock = {
                pressHome()
                killProcess()
                val launch =
                    Intent(action)
                        .setPackage(target)
                        .putExtra("title", "mini")
                        .putExtra("imageWidth", WIDTH)
                        .putExtra("imageHeight", HEIGHT)
                startActivityAndWait(launch)
                check(device.wait(Until.hasObject(frame), TIMEOUT_MS))
            },
        ) {
            val picture = checkNotNull(device.findObject(frame))
            val bounds = picture.visibleBounds
            val left = bounds.left + bounds.width() / INSET
            val right = bounds.right - bounds.width() / INSET
            val y = bounds.centerY()
            check(device.swipe(bounds.centerX(), y, left, y, STEPS))
            repeat(SWEEPS) {
                check(device.swipe(left, y, right, y, STEPS))
                check(device.swipe(right, y, left, y, STEPS))
            }
            picture.pinchOpen(EXPANSION)
            check(device.swipe(bounds.centerX(), y, right, y, STEPS))
            val button = checkNotNull(device.findObject(earlier))
            repeat(HOLDS) { button.click(HOLD_MS) }
            device.waitForIdle()
        }
    }

    private companion object {
        const val WIDTH = 1600
        const val HEIGHT = 1200
        const val ITERATIONS = 3
        const val SWEEPS = 5
        const val STEPS = 60
        const val INSET = 10
        const val HOLDS = 2
        const val HOLD_MS = 600L
        const val TIMEOUT_MS = 10_000L

        // UiAutomator starts at 40% of the final pointer span for a 2.5× pinch.
        const val EXPANSION = 0.60f
    }
}
