package studio.ui.phone.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.InteractionView
import studio.engine.query.NotebookReader
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PreparedSheetHost
import studio.ui.kit.components.QuietButton
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.toEdges
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ArgumentLinks
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

internal typealias InstalledMount = PhoneMount<AppRoute, PluginRequest, studio.ui.phone.plugin.PlaybackServices>

private const val INITIAL_PULSE = 0

@Stable
internal class InstalledSurfaces(
    val installation: PhoneInstallation,
    private val scope: CoroutineScope,
) {
    private val session = installation.owner
    private val plugins = installation.plugins
    private val notebook = NotebookReader(session, installation.title.manifest)
    lateinit var mount: InstalledMount
        private set

    fun attach(value: InstalledMount) {
        check(!::mount.isInitialized)
        mount = value
    }

    private var shown by mutableStateOf<PluginRequest?>(null)
    private var host: SurfaceLayer<Target, InteractionView>? = null
    private var pulseRevision by mutableIntStateOf(INITIAL_PULSE)

    val showingSheet: Boolean get() = mount.controller.state.modal != null && shown?.usesSheet == true

    val arguments =
        ArgumentLinks(session, { host?.pin(it) }) {
            shown?.kind == "cross" && host != null && mount.controller.state.overlay
                ?.pinned == true
        }

    /** A restored prompt must already own the first frame. The watcher starts only after commit. */
    fun prepare(frame: SessionState) {
        val request = visiblePrompt(frame)?.automaticRequest() ?: return
        install(request.forScene(frame.director.scene != null))?.prepare()
    }

    fun present(input: PluginRequest) {
        val request = input.forScene(session.state.value.director.scene != null)
        val prompt = request.interaction
        val key = prompt.index.toString()
        val old = mount.controller.state.overlay
        if (old?.pinned == true && shown == request) {
            if (!arguments.resume()) host?.pin(false)
            return
        }
        if (old?.required == true && old.key != key) return
        install(request)?.present()
    }

    private fun install(request: PluginRequest): SurfaceLayer<Target, InteractionView>? {
        val layer = request.layer(request.interaction.index.toString())
        val choices = if (request.kind == "card") installation.tools.choices else null
        val next = mount.sessionSurface(session, layer, scope, choices) ?: return null
        host = next
        shown = request
        return next
    }

    fun back(target: BackTarget) {
        val state = mount.controller.state
        if (target != PhoneReducer.backTarget(state)) return
        if (!state.locked && state.scene == null && arguments.resume()) return
        if (target == BackTarget.Pulse) pulseRevision++
        if (target == BackTarget.DismissOverlay && host != null) host?.dismiss() else mount.controller.back(target)
    }

    private fun visiblePrompt(frame: SessionState): InteractionView? {
        val prompt = frame.interaction ?: return null
        if (frame.director.locked || frame.director.gate != null) return null
        if (frame.director.awaitingInput(prompt.context)) return null
        if (prompt.present == Presentation.CARD && frame.decisionContext == null) return null
        return prompt.overlayUnlessInline(notebook.inline(frame))
    }

    @Composable
    fun bindMessageLinks() {
        DisposableEffect(mount, installation) {
            val links = installation.tools.links
            links.attach(installation, mount)
            onDispose { links.detach(mount) }
        }
    }

    @Composable
    fun observe() {
        LaunchedEffect(this) {
            host?.observeOwner()
            session.state
                .map(::visiblePrompt)
                .distinctUntilChanged()
                .collect { prompt ->
                    if (shown?.interaction != prompt) {
                        val old = mount.controller.state.overlay
                        if (old != null && old.key == shown?.interaction?.index?.toString()) {
                            mount.controller.dispatch(PhoneAction.HideOverlay(old.key, old.owner))
                        }
                        host = null
                        shown = null
                        val request = prompt?.automaticRequest() ?: return@collect
                        mount.navigation.beforeModal()
                        present(request)
                    }
                }
        }
    }

    @Composable
    fun promptBar() {
        val request = shown ?: return
        val receiver = host ?: return
        val prompt = request.interaction.prompt.ifBlank { mount.host.title.manifest.name }
        pinnedPrompt(prompt) { if (!arguments.resume()) receiver.pin(false) }
    }

    @Composable
    fun draw(overlay: Overlay) {
        val request = shown ?: return
        val receiver = host ?: return
        if (request.interaction.index.toString() != overlay.key) return
        key(receiver) {
            val pulse = if (overlay.required) questionPulse(pulseRevision) else Modifier
            val rest = if (request.interaction.automaticRequest() == null) Modifier else Modifier.afterTapping()
            toolVisibility(overlay.pinned) { Box(rest) { content(request, receiver, overlay, pulse) } }
            BackHandler(enabled = !overlay.pinned) {
                val state = mount.controller.state
                if (state.modal === overlay) back(PhoneReducer.backTarget(state))
            }
        }
    }

    @Composable
    private fun content(
        request: PluginRequest,
        receiver: SurfaceLayer<Target, InteractionView>,
        overlay: Overlay,
        pulse: Modifier,
    ) {
        if (overlay.coversContext) {
            Box(Modifier.toEdges().fillMaxSize().background(Studio.colors.surface0))
            installation.instrument(request.interaction, pulse, ::present) {
                plugins.surface(request.kind).Surface(request, receiver)
            }
            return
        }
        if (request.usesSheet) {
            decisionSheet(request, receiver, overlay, pulse)
            return
        }
        val colors = Studio.colors
        Box(Modifier.toEdges().fillMaxSize().background(colors.scrim))
        Box(
            Modifier
                .fillMaxSize()
                .then(dialogFocus())
                .pointerInput(receiver) {
                    detectTapGestures { if (!overlay.required) receiver.dismiss() }
                }.padding(Studio.dimens.space24),
            contentAlignment = Alignment.Center,
        ) {
            if (request.interaction.present == Presentation.DIALOG) {
                Box(pulse) { dialog(request.interaction, receiver::choose) }
            } else {
                Column(pulse.background(colors.surface1, Studio.shapes.card).padding(Studio.dimens.space24)) {
                    controls(request, receiver)
                }
            }
        }
    }

    @Composable
    private fun decisionSheet(
        request: PluginRequest,
        receiver: SurfaceLayer<Target, InteractionView>,
        overlay: Overlay,
        pulse: Modifier,
    ) {
        val heading = Studio.lexicon.text(LexKeys.DECISION_TITLE)
        val sheet =
            remember(heading, receiver, overlay.required, pulse) {
                BottomSheet(heading, required = overlay.required) {
                    Column(pulse) { controls(request, receiver) }
                }
            }
        if (request.canPin()) {
            // A minimized instrument keeps its input state but yields Back, focus and the menu slot.
            PreparedSheetHost(sheet, !overlay.pinned, receiver::dismiss) {}
        } else if (mount.controller.state.scene != null) {
            sceneQuestion(sheet, receiver::dismiss)
        } else {
            phoneSheet(sheet, receiver::dismiss)
        }
    }

    @Composable
    private fun dialog(
        interaction: InteractionView,
        choose: (Int) -> Unit,
    ) {
        val title = mount.host.title
        val view = session.state.value.view
        val last = view.items(interaction.context).lastOrNull() as? Item.Pill
        val permission = last?.takeIf { it.seq == view.revealed && it.event.kind == "perm.request" }?.event
        val caller = permission?.fields?.get("app")
        val context = interaction.context as? OpContext.InApp
        val app = title.manifest.apps.firstOrNull { if (caller == null) it.id == context?.id else it.label == caller }
        val phone = title.manifest.phone.owner
        val name = app?.label ?: caller ?: (if (phone.isBlank()) "Phone" else "$phone’s phone")
        val permissions = permission?.fields?.get("perms")
        val question = listOfNotNull(permissions, interaction.prompt).filter(String::isNotBlank).joinToString("\n\n")
        val fallback = app?.let { plugins.app(it.kind)?.defaultIcon } ?: if (caller == null) Icons.Lock else Icons.Grid
        val prompt = SystemPrompt(name, question, interaction.options.map { it.label })
        installedDialog(prompt, { installedAppIcon(mount.host, app?.icon, fallback, Studio.colors.accent) }, choose)
    }

    @Composable
    private fun controls(
        request: PluginRequest,
        receiver: SurfaceLayer<Target, InteractionView>,
    ) {
        if (request.canPin()) {
            val label = mount.host.title.lexicon["phone.minimize"] ?: "Minimize"
            QuietButton(label, { receiver.pin(true) })
        }
        plugins.surface(request.kind).Surface(request, receiver)
        proofExit(request.interaction, receiver::dismiss)
    }
}

private fun InteractionView.automaticRequest(): PluginRequest? =
    when (present) {
        Presentation.DIALOG -> PluginRequest("dialog", this)
        Presentation.CARD -> PluginRequest("card", this)
        else -> null
    }

/** Choose from the published director frame. Shell navigation may receive the scene one frame later. */
internal fun PluginRequest.forScene(active: Boolean): PluginRequest =
    if (active && usesSheet && style != SurfaceStyle.Sheet) copy(style = SurfaceStyle.Sheet) else this

private val PluginRequest.usesSheet: Boolean get() = kind == "card" && interaction.present != Presentation.DIALOG

private fun PluginRequest.layer(key: String): SurfaceRequest<InteractionView> {
    val canRoam = interaction.present == Presentation.TOOL
    val layout = if (canRoam && kind != "card") SurfaceStyle.Full else style
    return SurfaceRequest(key, interaction, layout, !canRoam && interaction.waits, canPin = canPin())
}

private fun PluginRequest.canPin(): Boolean =
    style == SurfaceStyle.Sheet &&
        (interaction.present == Presentation.TOOL || interaction.present == Presentation.PROOF)

/** Only the page owns an inline notebook choice. Ordinary cards still go through the phone. */
internal fun InteractionView.overlayUnlessInline(inline: InteractionView?): InteractionView? =
    takeUnless { present == Presentation.CARD && this == inline }
