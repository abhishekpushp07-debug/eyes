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

internal val exampleDate = StoryDate(2024, 4, 17)
