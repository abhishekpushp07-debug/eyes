package studio.benchmark

import android.content.Intent
import android.os.SystemClock
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

class ViewerBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Test
    fun coldThenWarm() {
        val args = InstrumentationRegistry.getArguments()
        val target = requireNotNull(args.getString("viewerPackage"))
        val run = requireNotNull(args.getString("viewerRun"))
        val action =
            Intent()
                .setClassName(target, "studio.render.scene3d.fixture.ViewerActivity")
                .putExtra("model", requireNotNull(args.getString("viewerModel")))
                .putExtra("reference", args.getString("viewerTier") == "reference")
        benchmark.measureRepeated(
            packageName = target,
            metrics = listOf(FrameTimingMetric()),
            startupMode = StartupMode.COLD,
            iterations = ITERATIONS,
            setupBlock = { pressHome() },
        ) {
            // Cold startup kills the process after setup. Both opens share the new process and engine.
            val serial = iteration?.inc() ?: WARMUP
            startActivityAndWait(action.putExtra("run", "$run-$serial"))
            device.button("Open pin")
            repeat(OPENS) { device.exercise("$run-$serial $it") }
        }
    }

    private fun UiDevice.button(label: String) {
        checkNotNull(wait(Until.findObject(By.text(label)), TIMEOUT)) { "Can't find $label" }.click()
    }

    private fun UiDevice.exercise(token: String) {
        button("View in 3D")
        awaitRecord("ready $token ")
        val label = By.desc("Painted box, Benchmark object")
        val frame = checkNotNull(wait(Until.findObject(label), TIMEOUT))
        val box = frame.visibleBounds
        val left = box.left + box.width() / QUARTER
        val right = box.right - box.width() / QUARTER
        val mid = box.centerY()
        val until = SystemClock.uptimeMillis() + ORBIT
        do {
            check(swipe(left, mid, right, mid, STEPS))
            check(swipe(right, mid, left, mid, STEPS))
        } while (SystemClock.uptimeMillis() < until)
        frame.pinchOpen(PINCH)
        frame.pinchClose(PINCH)
        // The target posts a single delayed count after the last pinch settles. No per-frame polling.
        SystemClock.sleep(REST)
        awaitRecord("end $token ")
        button("Close")
        check(wait(Until.gone(label), TIMEOUT))
    }

    private fun UiDevice.awaitRecord(expected: String) {
        val end = SystemClock.uptimeMillis() + TIMEOUT
        do {
            val records = executeShellCommand("logcat -d -t 100 -s ViewerMetrics:I")
            if (expected in records) return
            SystemClock.sleep(POLL)
        } while (SystemClock.uptimeMillis() < end)
        error("Missing measurement $expected")
    }

    private companion object {
        const val TIMEOUT = 7_000L
        const val POLL = 50L
        const val WARMUP = 0
        const val ITERATIONS = 10
        const val OPENS = 2
        const val ORBIT = 5_000L
        const val REST = 3_350L
        const val STEPS = 84
        const val QUARTER = 4
        const val PINCH = 0.55f
    }
}
