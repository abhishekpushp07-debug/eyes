package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.SurfaceStyle

/** The phone host owns the overlay. This renderer handles only options exposed by the session. */
internal class RegisteredCardPlugin(
    private val renderer: CardRenderer,
    private val appearance: @Composable () -> CardAppearance,
    private val style: @Composable (SurfaceRequest) -> SurfaceStyle,
    private val input: @Composable (SurfaceRequest) -> CardInput,
) : SurfacePlugin {
    override val kind: String = "card"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        // A successor can have the very same prompt. Never transfer an armed choice to its host.
        val card = remember(renderer, request, host) { renderer.mount(request.interaction, host) } ?: return
        mountedCardView(card, style(request), appearance(), input(request))
    }
}
