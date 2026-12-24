package studio.apps.files

import androidx.compose.runtime.Composable
import studio.kernel.StoryDate
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

internal fun fileFrames(
    name: String,
    view: @Composable () -> Unit,
) {
    for (dark in listOf(false, true)) {
        val config = ShotConfig.PhoneTall.copy(dark = dark)
        Shot.capture(name, config) { StudioTheme(dark = config.dark) { view() } }
    }
}

private const val YEAR = 2024
private const val MONTH = 4
private const val DAY = 17
internal const val EVEN = 0
internal val exampleDate = StoryDate(YEAR, MONTH, DAY)
