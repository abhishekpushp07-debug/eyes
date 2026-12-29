package studio.apps.social

import androidx.compose.runtime.Composable
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

private const val NORMAL = 1f
private val scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT)
private val devices = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)

/** All faces of a list. The lower edge cuts it off, so the audit of touch targets cannot look at it. */
internal fun longScreen(
    name: String,
    language: String = ENGLISH,
    content: @Composable () -> Unit,
) {
    val faces = devices.flatMap { device -> scales.map { device.copy(fontScale = it) } }
    for (config in faces.flatMap { listOf(it.copy(dark = true), it.copy(dark = false)) }) {
        Shot.capture(name, config) {
            StudioTheme(dark = config.dark) { spokenIn(language, content) }
        }
    }
}
