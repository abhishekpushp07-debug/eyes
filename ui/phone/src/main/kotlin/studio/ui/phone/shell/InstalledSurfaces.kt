package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.InteractionView
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.QuietButton
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

internal typealias InstalledMount = PhoneMount<AppRoute, PluginRequest, studio.ui.phone.plugin.PlaybackServices>

@Stable
internal class InstalledSurfaces(
    val installation: PhoneInstallation,
    private val scope: CoroutineScope,
) {
    private val session = installation.owner
    private val plugins = installation.plugins
    lateinit var mount: InstalledMount
        private set

    fun attach(value: InstalledMount) {
        check(!::mount.isInitialized)
        mount = value
    }

    private var shown by mutableStateOf<PluginRequest?>(null)
    private var host: SurfaceLayer<Target, InteractionView>? = null

    fun present(request: PluginRequest) {
        val prompt = request.interaction
        val key = prompt.index.toString()
        val old = mount.controller.state.overlay
        if (old?.pinned == true && shown == request) {
            host?.pin(false)
            return
        }
        if (old?.required == true && old.key != key) return
        val layer = SurfaceRequest(key, prompt, request.style, !prompt.dismissible, canPin = request.canPin())
        val next = mount.sessionSurface(session, layer, scope) ?: return
        host = next
        shown = request
        next.present()
    }

    fun back(target: BackTarget) {
        if (target == BackTarget.DismissOverlay && host != null) host?.dismiss() else mount.controller.back(target)
    }

    @Composable
    fun observe() {
        LaunchedEffect(this) {
            session.state
                .map { frame ->
                    frame.interaction.takeIf { !frame.director.locked && frame.director.gate == null }
                }.distinctUntilChanged()
                .collect { prompt ->
                    if (shown?.interaction != prompt) {
                        val old = mount.controller.state.overlay
                        if (old != null && old.key == shown?.interaction?.index?.toString()) {
                            mount.controller.dispatch(PhoneAction.HideOverlay(old.key, old.owner))
                        }
                        host = null
                        shown = null
                        if (prompt != null) {
                            when (prompt.present) {
                                Presentation.DIALOG -> present(PluginRequest("dialog", prompt))
                                Presentation.CARD -> present(PluginRequest("card", prompt))
                                else -> return@collect
                            }
                        }
                    }
                }
        }
    }

    @Composable
    fun promptBar() {
        val request = shown ?: return
        val receiver = host ?: return
        val prompt = request.interaction.prompt.ifBlank { mount.host.title.manifest.name }
        pinnedPrompt(prompt) { receiver.pin(false) }
    }

    @Composable
    fun draw(overlay: Overlay) {
        val request = shown ?: return
        val receiver = host ?: return
        if (request.interaction.index.toString() != overlay.key) return
        key(receiver) {
            toolVisibility(overlay.pinned) { content(request, receiver, overlay.required) }
        }
    }

    @Composable
    private fun content(
        request: PluginRequest,
        receiver: SurfaceLayer<Target, InteractionView>,
        required: Boolean,
    ) {
        val colors = Studio.colors
        val type = Studio.type
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .pointerInput(receiver) {
                    detectTapGestures { if (!required) receiver.dismiss() }
                }.padding(Studio.dimens.space24),
            contentAlignment = Alignment.Center,
        ) {
            if (request.interaction.present == Presentation.DIALOG) {
                val prompt = request.interaction
                val words = prompt.options.map { it.label }
                val style =
                    PromptStyle(
                        colors.surface1,
                        type.header.copy(color = colors.onSurfaceHigh),
                        type.body.copy(color = colors.onSurfaceHigh),
                        type.body.copy(color = colors.accent),
                    )
                systemPrompt(SystemPrompt(mount.host.title.manifest.name, prompt.prompt, words), style, {
                    Icon(Icons.Phone, null)
                }, receiver::choose)
            } else {
                Column(Modifier.background(colors.surface1, Studio.shapes.card).padding(Studio.dimens.space24)) {
                    if (request.canPin()) {
                        val label = mount.host.title.lexicon["phone.minimize"] ?: "Minimize"
                        QuietButton(label, { receiver.pin(true) })
                    }
                    plugins.surface(request.kind).Surface(request, receiver)
                }
            }
        }
    }
}

private fun PluginRequest.canPin(): Boolean =
    style == SurfaceStyle.Sheet &&
        (interaction.present == Presentation.TOOL || interaction.present == Presentation.PROOF)
