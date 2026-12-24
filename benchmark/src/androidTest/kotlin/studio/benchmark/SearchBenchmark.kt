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

    private enum class Stage { TYPING, UPDATE, OPEN }

    @Test
    fun typing() = measure(Stage.TYPING)

    @Test
    fun results() = measure(Stage.UPDATE)

    @Test
    fun navigation() = measure(Stage.OPEN)

    /** Isolate typing from scrolling and navigation, which would otherwise inflate its frame budget. */
    private fun measure(stage: Stage) {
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
                when (stage) {
                    Stage.TYPING -> Unit
                    Stage.UPDATE -> enterWord(PREFIX, MESSAGES)
                    Stage.OPEN -> enterWord(WORD, MATCHES)
                }
            },
        ) {
            when (stage) {
                Stage.TYPING -> enterWord(WORD, MATCHES)
                Stage.UPDATE -> enterWord(WORD, MATCHES, PREFIX.length)
                Stage.OPEN -> openFifth()
            }
        }
    }

    private fun MacrobenchmarkScope.enterWord(
        word: String,
        count: Int,
        start: Int = NO_STEPS,
    ) {
        for (letter in word.drop(start)) {
            val next = SystemClock.uptimeMillis() + INTERVAL
            check(device.pressKeyCode(KeyEvent.KEYCODE_A + (letter - 'a')))
            SystemClock.sleep((next - SystemClock.uptimeMillis()).coerceAtLeast(NO_DELAY))
        }
        check(device.wait(Until.hasObject(By.res(FIELD).text(word)), TIMEOUT))
        check(device.wait(Until.hasObject(By.res(RESULTS)), TIMEOUT))
        check(device.wait(Until.hasObject(By.res("search.size.$count")), TIMEOUT))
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
        val opened = By.res("search.opened").textContains("Dispatch $FIFTH_INDEX ")
        check(device.wait(Until.hasObject(opened), TIMEOUT))
    }

    private companion object {
        const val ITERATIONS = 5
        const val MESSAGES = 2_000
        const val STRIDE = 2
        const val MATCHES = MESSAGES / STRIDE
        const val FIFTH_POSITION = 5
        const val FIFTH_INDEX = MESSAGES - FIFTH_POSITION * STRIDE
        const val PREFIX = "discovere"
        const val WORD = "discovered"
        const val FIELD = "search.field"
        const val RESULTS = "search.results"
        const val FIFTH = "search.result.$FIFTH_POSITION"
        const val NO_DELAY = 0L
        const val INTERVAL = 120L
        const val TIMEOUT = 10_000L
        const val SCROLL_STEPS = 8
        const val DISTANCE = 0.4f
    }
}
