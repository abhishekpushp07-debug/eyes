package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import studio.engine.query.InteractionView
import studio.script.model.ir.Target

@Immutable
public data class SurfaceRequest(
    val kind: String,
    val interaction: InteractionView,
    val style: SurfaceStyle = SurfaceStyle.Sheet,
)

@Stable
public interface SurfacePlugin {
    public val kind: String

    @Composable
    public fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    )
}
