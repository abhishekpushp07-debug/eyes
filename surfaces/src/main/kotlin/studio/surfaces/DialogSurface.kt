package studio.surfaces

import androidx.compose.runtime.Composable
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.shell.PromptStyle
import studio.ui.phone.shell.SystemPrompt
import studio.ui.phone.shell.systemPrompt

/** The shell's required overlay owns dismissal. A dialog exposes only authored actions. */
@Composable
internal fun dialogSurface(
    prompt: SystemPrompt,
    style: PromptStyle,
    host: SurfaceHost<*>,
    icon: @Composable () -> Unit,
) {
    systemPrompt(prompt, style, icon, host::choose)
}
