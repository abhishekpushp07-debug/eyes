package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import studio.ui.kit.StudioTheme
import studio.ui.settings.panel.DoorScreen

/** The title itself is still sealed, so its door bears the name under which the app lies on his phone. */
@Composable
internal fun PanelDoor(
    panel: PanelHost,
    door: ShutDoor,
) {
    val context = LocalContext.current
    val name = remember(context) { context.applicationInfo.loadLabel(context.packageManager).toString() }
    StudioTheme { DoorScreen(name, door.state, door.keyLost, panel::enter) }
}
