package studio.benchmark

import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

/** The benchmark-only activity installs the same word in enough messages to scroll a full screen. */
class SearchBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    private val args = InstrumentationRegistry.getArguments()
    private val target = requireNotNull(args.getString("searchTargetPackage"))
    private val action = requireNotNull(args.getString("searchAction"))

    @Test
    fun typing() = measure(navigate = false)

    @Test
    fun results() = measure(navigate = true)

    /** Isolate typing from scrolling and navigation, which would otherwise inflate its frame budget. */
    private fun measure(navigate: Boolean) {
        benchmark.measureRepeated(
            packageName = target,
            metrics = listOf(FrameTimingMetric()),
            iterations = ITERATIONS,
            startupMode = StartupMode.COLD,
            setupBlock = {
                pressHome()
                val intent = Intent(action).setPackage(target).putExtra("messages", MESSAGES)
                startActivityAndWait(intent)
                checkNotNull(device.wait(Until.findObject(By.res(FIELD)), TIMEOUT)).click()
                check(device.wait(Until.hasObject(By.res(FIELD).focused(true)), TIMEOUT))
                device.waitForIdle()
                if (navigate) enterWord()
            },
        ) {
            if (navigate) openFifth() else enterWord()
        }
    }

    private fun MacrobenchmarkScope.enterWord() {
        for (letter in WORD) {
            val next = SystemClock.uptimeMillis() + INTERVAL
            check(device.pressKeyCode(KeyEvent.KEYCODE_A + (letter - 'a')))
            SystemClock.sleep((next - SystemClock.uptimeMillis()).coerceAtLeast(NO_DELAY))
        }
        check(device.wait(Until.hasObject(By.res(FIELD).text(WORD)), TIMEOUT))
        check(device.wait(Until.hasObject(By.res(RESULTS)), TIMEOUT))
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.openFifth() {
        val list = checkNotNull(device.findObject(By.res(RESULTS)))
        check(list.isScrollable)
        val fifth = By.res(FIFTH)
        val initiallyVisible = device.hasObject(fifth)
        list.scroll(Direction.DOWN, DISTANCE)
        if (initiallyVisible && !device.hasObject(fifth)) list.scroll(Direction.UP, DISTANCE)
        // With the keyboard still open a compact screen may fit fewer than four rows.
        var remaining = SCROLL_STEPS
        while (!device.hasObject(fifth) && remaining > 0) {
            list.scroll(Direction.DOWN, DISTANCE)
            remaining--
        }
        val row = checkNotNull(device.wait(Until.findObject(fifth), TIMEOUT))
        row.click()
        check(device.wait(Until.hasObject(By.res("search.opened")), TIMEOUT))
    }

    private companion object {
        const val ITERATIONS = 5
        const val MESSAGES = 2_000
        const val WORD = "discovered"
        const val FIELD = "search.field"
        const val RESULTS = "search.results"
        const val FIFTH = "search.result.5"
        const val NO_DELAY = 0L
        const val INTERVAL = 120L
        const val TIMEOUT = 10_000L
        const val SCROLL_STEPS = 8
        const val DISTANCE = 0.4f
    }
}
