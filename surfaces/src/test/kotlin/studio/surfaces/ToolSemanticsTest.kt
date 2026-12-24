package studio.surfaces

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.vm.Input
import studio.kernel.StoryDate
import studio.script.model.ir.Target
import studio.surfaces.clock.ClockAction
import studio.surfaces.clock.ClockAnswers
import studio.surfaces.clock.ClockStyle
import studio.surfaces.clock.clockPanel
import studio.surfaces.search.TimeControls
import studio.surfaces.search.TimeSearch
import studio.surfaces.search.TimeStrip
import studio.ui.kit.StudioTheme
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolSemanticsTest {
    @Test
    fun selectAnIntervalThroughOnlyCustomActions() {
        val interval = Target.Time(FROM, TO)
        ClockFixture(interval).use { run ->
            run.uncover()
            val page = checkNotNull(run.open(run.file(LOG), ClockAnswers(intervals = true)))
            val plain = TextStyle.Default
            val style = ClockStyle(plain, plain, plain, "Choose time", "min")
            inspect({ clockPanel(ClockAction(page), style, Modifier.fillMaxSize()) }) { rows ->
                val controls = rows.filter { it.any { action -> action.label == "Select as start" } }
                check(controls.size == TWO)
                check(controls.first().single { it.label == "Select as start" }.action())
                check(controls.last().single { it.label == "Select as end" }.action())
                run.assertOnly(Input.Submit(ZERO, interval))
            }
        }
    }

    @Test
    fun bothHandlesOfferFourMinuteAdjustments() {
        val day = StoryDate(YEAR, ONE, ONE)
        val window = TimeSearch(day)
        val controls = TimeControls(setOf(day), { _, _ -> ZERO }, {}, { it.name }, { it.toString() })
        inspect({ TimeStrip(window, controls) }) { rows ->
            val handles = rows.filter { it.size == FOUR }
            check(handles.size == TWO)
            check(
                handles.all { actions ->
                    actions.map { it.label }.toSet() ==
                        setOf("-10 min", "-1 min", "+1 min", "+10 min")
                },
            )
        }
    }

    private fun inspect(
        content: @Composable () -> Unit,
        verify: (List<List<CustomAccessibilityAction>>) -> Unit,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent { StudioTheme(dark = false) { content() } }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, WIDTH, HEIGHT)
            val root = view.getChildAt(ZERO) as RootForTest
            root.measureAndLayoutForTest()
            val nodes = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
            verify(nodes.mapNotNull { it.config.getOrNull(SemanticsActions.CustomActions) })
        }
    }

    private companion object {
        const val YEAR = 2024
        const val WIDTH = 412
        const val HEIGHT = 915
    }
}
