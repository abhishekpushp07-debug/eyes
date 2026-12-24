package studio.benchmark

import android.content.Intent
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

class ChatScrollBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Test
    fun scroll() {
        val args = InstrumentationRegistry.getArguments()
        val target = requireNotNull(args.getString("chatTargetPackage"))
        val action = requireNotNull(args.getString("threadAction"))
        val listId = requireNotNull(args.getString("listId"))
        benchmark.measureRepeated(
            packageName = target,
            metrics = listOf(FrameTimingMetric()),
            iterations = ITERATIONS,
            startupMode = StartupMode.COLD,
            setupBlock = { pressHome() },
            // AndroidX performs its cold reset after setup. Launch the fixture again for each measured iteration.
            measureBlock = {
                startActivityAndWait(Intent(action).setPackage(target))
                check(device.wait(Until.hasObject(By.res(target, listId)), TIMEOUT_MS))
                val list = checkNotNull(device.findObject(By.res(target, listId)))
                check(list.isScrollable) { "The synthetic conversation must be scrollable" }
                for (direction in listOf(Direction.UP, Direction.DOWN)) {
                    repeat(FLINGS) {
                        list.fling(direction)
                        device.waitForIdle()
                    }
                }
            },
        )
    }

    private companion object {
        const val ITERATIONS = 5
        const val FLINGS = 5
        const val TIMEOUT_MS = 10_000L
    }
}
