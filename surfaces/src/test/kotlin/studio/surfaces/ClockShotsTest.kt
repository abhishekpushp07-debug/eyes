package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Target
import studio.surfaces.clock.ClockAction
import studio.surfaces.clock.ClockAnswers
import studio.surfaces.clock.ClockStyle
import studio.surfaces.clock.clockPanel
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ClockShotsTest {
    @Test
    fun statementsSelectionAndDeduction() {
        clockFrame("info", InfoTarget(GROUP, "a"))
        clockFrame("interval", Target.Time(FROM, TO))
        clockFrame("deduction")
    }
}

internal fun clockFrame(
    name: String,
    target: Target? = null,
    config: ShotConfig = ShotConfig.PhoneTall,
) {
    ClockFixture(target).use { run ->
        val answers = ClockAnswers(rows = target is InfoTarget, intervals = target is Target.Time)
        val clock = checkNotNull(run.open(run.info, answers))
        if (answers.intervals) check(clock.tap(clock.dots.first()))
        Shot.capture("clock-$name", config) {
            StudioTheme(dark = config.dark) {
                val style =
                    ClockStyle(
                        Studio.type.title.copy(color = Studio.colors.onSurfaceHigh),
                        Studio.type.body.copy(color = Studio.colors.onSurfaceMedium),
                        Studio.type.label.copy(color = Studio.colors.accent),
                        "Choose time",
                        "min",
                    )
                clockPanel(
                    ClockAction(clock),
                    style,
                    Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space12),
                )
            }
        }
    }
}
