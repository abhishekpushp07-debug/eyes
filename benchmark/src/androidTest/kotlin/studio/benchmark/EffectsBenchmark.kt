package studio.benchmark

import android.content.Intent
import android.os.SystemClock
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

class EffectsBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Test
    fun chatOn() = measure(CHAT, true)

    @Test
    fun chatOff() = measure(CHAT, false)

    @Test
    fun photoOn() = measure(PHOTO, true)

    @Test
    fun photoOff() = measure(PHOTO, false)

    private fun measure(
        scene: String,
        enabled: Boolean,
    ) {
        val arguments = InstrumentationRegistry.getArguments()
        val target = requireNotNull(arguments.getString("effectsPackage"))
        val marker = By.desc("effects-$scene-$enabled")
        val launch =
            Intent(Intent.ACTION_MAIN)
                .setClassName(target, "studio.app.StudioActivity")
                .putExtra("studio.effects.scene", scene)
                .putExtra("studio.effects.enabled", enabled)
        benchmark.measureRepeated(
            packageName = target,
            metrics = listOf(FrameTimingMetric()),
            iterations = ITERATIONS,
            startupMode = StartupMode.COLD,
            setupBlock = { pressHome() },
        ) {
            // Cold startup stops the target process after setup.
            startActivityAndWait(launch)
            check(device.wait(Until.hasObject(marker), TIMEOUT_MS)) { "Install the benchmark build" }
            if (scene == PHOTO) {
                SystemClock.sleep(PHOTO_MS)
            } else {
                val list = checkNotNull(device.wait(Until.findObject(By.res(target, "chat_timeline")), TIMEOUT_MS))
                check(list.isScrollable)
                for (direction in listOf(Direction.UP, Direction.DOWN)) {
                    repeat(FLINGS) {
                        list.fling(direction)
                        device.waitForIdle()
                    }
                }
            }
        }
    }

    private companion object {
        const val CHAT = "chat"
        const val PHOTO = "photo"
        const val ITERATIONS = 5
        const val FLINGS = 5
        const val TIMEOUT_MS = 10_000L
        const val PHOTO_MS = 5_000L
    }
}
