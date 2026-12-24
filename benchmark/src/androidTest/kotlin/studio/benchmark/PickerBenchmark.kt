package studio.benchmark

import android.content.Intent
import android.util.Log
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

class PickerBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Test
    fun openFilterAndSelect() {
        val args = InstrumentationRegistry.getArguments()
        val target = requireNotNull(args.getString("pickerTarget"))
        val nonce = requireNotNull(args.getString("pickerRun"))
        val tier = requireNotNull(args.getString("pickerTier"))
        val line = By.text("Sample conversation")
        var iteration = NONE
        benchmark.measureRepeated(
            packageName = target,
            metrics = listOf(FrameTimingMetric()),
            startupMode = StartupMode.COLD,
            iterations = ITERATIONS,
            setupBlock = {
                pressHome()
            },
        ) {
            startActivityAndWait(Intent().setClassName(target, ACTIVITY))
            check(device.wait(Until.hasObject(line), TIMEOUT))
            checkNotNull(device.findObject(line)).swipe(Direction.RIGHT, SWIPE)
            val marker = checkNotNull(device.wait(Until.findObject(By.descStartsWith("picker/")), TIMEOUT))
            val values = drawMetrics(marker.contentDescription.toString())
            val field = checkNotNull(device.findObject(By.desc("Search evidence")))
            for (n in FIRST..QUERY.length) {
                val prefix = QUERY.take(n)
                field.text = prefix
                check(device.wait(Until.hasObject(By.text(prefix)), TIMEOUT))
            }
            check(device.wait(Until.gone(By.descStartsWith("Ticket ")), TIMEOUT))
            val item = checkNotNull(device.wait(Until.findObject(By.desc("Map, Station")), TIMEOUT))
            item.click()
            check(device.wait(Until.hasObject(By.text("Map")), TIMEOUT))
            iteration++
            val elapsed = values.first()
            val jank = values[JANK]
            Log.i(TAG, "$nonce,$iteration,$tier,$PINS,${QUERY.length},$elapsed,$jank")
        }
    }

    private fun drawMetrics(marker: String): List<Long> {
        val values = marker.split('/').drop(PREFIX).map(String::toLong)
        check(values.size == VALUES && values[FRAME_COUNT] > NONE && values.last() == NO_DROPS)
        return values
    }

    private companion object {
        const val ACTIVITY = "studio.app.PickerBenchmarkActivity"
        const val TAG = "StudioPicker"
        const val QUERY = "map"
        const val ITERATIONS = 10
        const val PINS = 60
        const val TIMEOUT = 5_000L
        const val SWIPE = 0.85f
        const val VALUES = 4
        const val FRAME_COUNT = 1
        const val JANK = 2
    }
}

private const val PREFIX = 1
private const val NONE = 0
private const val NO_DROPS = 0L
private const val FIRST = 1
