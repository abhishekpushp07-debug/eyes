package studio.benchmark

import android.content.Intent
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

private const val WAIT_MS = 30_000L
private const val SWIPE = 0.75f
private const val RUNS = 10
private const val WIDTH = 1600
private const val HEIGHT = 1200
private val arguments get() = InstrumentationRegistry.getArguments()
private val app get() = requireNotNull(arguments.getString("profileTarget"))

/** Only the launch path is eligible for startup DEX layout. Both tests feed the baseline. */
class ProfileGenerator {
    @get:Rule
    val profile = BaselineProfileRule()

    @Test
    fun startup() {
        profile.collect(packageName = app, includeInStartupProfile = true) {
            pressHome()
            startActivityAndWait()
            find(By.text("Your library"))
            device.waitForIdle()
        }
    }

    @Test
    fun player() {
        profile.collect(packageName = app) {
            pressHome()
            val title = requireNotNull(arguments.getString("profileTitle"))
            val open = Intent().setClassName(app, "studio.app.StudioActivity")
            startActivityAndWait(open.putExtra("studio.debug.title", title))
            route()
            startActivityAndWait(Intent("$app.action.CHAT_SCROLL").setPackage(app))
            val list = find(By.res(app, "chat_timeline"))
            check(list.isScrollable)
            list.fling(Direction.UP)
            device.waitForIdle()
            list.fling(Direction.DOWN)
            picker()
            search()
            compare()
        }
    }

    /** A test title can choose its own labels. Require an observed UI milestone after every action. */
    private fun MacrobenchmarkScope.route() {
        for (stage in listOf("open", "receive", "reply", "send", "day")) {
            val selectors = requireNotNull(arguments.getString(stage)).split('|')
            for (selector in selectors) {
                val label = selector.substringAfter(':')
                require(label.isNotBlank())
                val control = find(if (selector.startsWith("desc:")) By.desc(label) else By.text(label))
                if (!selector.startsWith("wait:")) control.click()
                device.waitForIdle()
            }
        }
        find(By.text(requireNotNull(arguments.getString("dayReady"))))
    }

    private fun MacrobenchmarkScope.picker() {
        startActivityAndWait(Intent().setClassName(app, "studio.app.PickerBenchmarkActivity"))
        find(By.text("Sample conversation")).swipe(Direction.RIGHT, SWIPE)
        find(By.desc("Search evidence"))
    }

    private fun MacrobenchmarkScope.search() {
        startActivityAndWait(Intent("studio.benchmark.SEARCH").setPackage(app))
        val field = find(By.res("search.field"))
        field.click()
        field.text = "discovered"
        find(By.res("search.size.1000"))
    }

    private fun MacrobenchmarkScope.compare() {
        val compare = Intent("studio.app.COMPARE_BENCHMARK").setPackage(app)
        compare.putExtra("title", "mini").putExtra("imageWidth", WIDTH).putExtra("imageHeight", HEIGHT)
        startActivityAndWait(compare)
        find(By.res("compare_frame"))
    }

    private fun MacrobenchmarkScope.find(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector), WAIT_MS)) { "Missing profile checkpoint" }
}

/** Run these only after rebuilding and reinstalling with the collected profiles. */
class ProfileStartupBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Test
    fun withoutProfile() = cold(CompilationMode.None())

    @Test
    fun withProfile() = cold(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    private fun cold(mode: CompilationMode) {
        benchmark.measureRepeated(
            packageName = app,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = mode,
            iterations = RUNS,
            startupMode = StartupMode.COLD,
            setupBlock = { pressHome() },
        ) {
            startActivityAndWait()
        }
    }
}
