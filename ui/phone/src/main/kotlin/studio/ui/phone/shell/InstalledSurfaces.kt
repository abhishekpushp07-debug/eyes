package studio.ui.phone.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import studio.engine.query.InteractionView
import studio.engine.query.NotebookReader
import studio.engine.session.SessionState
import studio.engine.world.Ctx
import studio.script.model.LexKeys
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.phone.call.LocalCallPlace
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ArgumentLinks
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

internal typealias InstalledMount = PhoneMount<AppRoute, PluginRequest, studio.ui.phone.plugin.PlaybackServices>

private const val INITIAL_PULSE = 0

@Stable
internal class InstalledSurfaces(
    val installation: PhoneInstallation,
    private val scope: CoroutineScope,
) {
    private val session = installation.owner
    private val notebook = NotebookReader(session, installation.title.manifest)
    lateinit var mount: InstalledMount
        private set

    fun attach(value: InstalledMount) {
        check(!::mount.isInitialized)
        mount = value
    }

    private val memory = ToolMemory()
    private var shown by mutableStateOf<PluginRequest?>(null)
    private var host: SurfaceLayer<Target, InteractionView>? = null
    private var pulseRevision by mutableIntStateOf(INITIAL_PULSE)

    /** Says it where every refusal is said. */
    var late: () -> Unit = {}

    val showingSheet: Boolean get() = mount.controller.state.modal != null && shown?.usesSheet == true

    val arguments =
        ArgumentLinks(session, ::lookAround) {
            val tool = shown?.takeIf { it.kind == it.interaction.tool }?.interaction
            val phone = mount.controller.state
            val put = tool?.roams == true && host != null && phone.overlay?.pinned == true
            put || phone.away
        }

    /** The page has gone when this is over, so the story can begin to speak. */
    val lead: suspend (Ctx) -> Unit = { to -> scope.launch { mount.navigation.followChoice(to) }.join() }

    /** He goes through his phone. A tool waits under its bar, and the room of a scene waits as he left it. */
    private fun lookAround(away: Boolean) {
        host?.pin(away)
        val frame = session.state.value
        if (frame.director.scene == null && !mount.controller.state.away) return
        mount.controller.dispatch(PhoneAction.StepOut(away))
        mount.controller.synchronize(frame)
    }

    /** A restored prompt must already own the first frame. The watcher starts only after commit. */
    fun prepare(frame: SessionState) {
        val prompt = visiblePrompt(frame) ?: return
        val covered = prompt.coveredByRoom(frame.director)
        install((prompt.automaticRequest(covered) ?: return).forScene(covered))?.prepare()
    }

    fun present(input: PluginRequest) {
        val prompt = input.interaction
        val request = input.forScene(prompt.coveredByRoom(session.state.value.director))
        val key = prompt.index.toString()
        val old = mount.controller.state.overlay
        if (old != null && shown == request) {
            // It lies there as he left it.
            if (old.pinned && !arguments.resume()) host?.pin(false)
            return
        }
        if (old?.required == true && old.key != key) return
        install(request)?.present()
    }

    private fun install(request: PluginRequest): SurfaceLayer<Target, InteractionView>? {
        val prompt = request.interaction
        val layer = request.layer(prompt.index.toString(), prompt.coveredByRoom(session.state.value.director))
        val choices = if (request.kind == "card") installation.tools.choices else null
        val next = mount.sessionSurface(session, layer, scope, choices) { late() } ?: return null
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
        if (prompt.context == OpContext.InScene && installation.roomAt(frame) != null) return null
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
        val tools = LocalToolMemory.current ?: memory
        LaunchedEffect(this, tools) { session.state.collect { tools.follow(session, it) } }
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
                        val covered = prompt?.coveredByRoom(session.state.value.director) == true
                        val request = prompt?.automaticRequest(covered) ?: return@collect
                        mount.navigation.beforeModal()
                        present(request)
                    }
                }
        }
    }

    @Composable
    fun promptBar() {
        val request = shown ?: return roomBar()
        val receiver = host ?: return
        val prompt = request.interaction.prompt
        val word = installation.wordFor(request.interaction.tool.orEmpty(), prompt)
        val held = word?.takeIf { request.kind != "card" } ?: Studio.lexicon.text(LexKeys.DECISION_SHOW_OPTIONS)
        pinnedPrompt(prompt.without(word.orEmpty()).ifBlank { mount.host.title.manifest.name }, held) {
            if (!arguments.resume()) receiver.pin(false)
        }
    }

    /** The way back into the room, under its name. */
    @Composable
    private fun roomBar() {
        val frame = session.state.value
        val name = installation.roomAt(frame)?.open(frame) ?: return
        pinnedPrompt(name) { if (!arguments.resume()) lookAround(false) }
    }

    @Composable
    fun draw(overlay: Overlay) {
        val request = shown ?: return
        val receiver = host ?: return
        if (request.interaction.index.toString() != overlay.key) return
        key(Steady(receiver)) {
            val pulse = if (overlay.required) questionPulse(pulseRevision) else Modifier
            // Who comes last is asked first. A page over the whole screen may take Back, a sheet does not.
            if (overlay.coversContext) phoneBack(overlay)
            toolVisibility(overlay.pinned) {
                Box { remembered(request) { surfaceContent(request, receiver, overlay, pulse) } }
            }
            if (!overlay.coversContext) phoneBack(overlay)
        }
    }

    @Composable
    private fun remembered(
        request: PluginRequest,
        tool: @Composable () -> Unit,
    ) {
        val question = request.interaction.index
        val name = remember(question) { session.state.value.nameOf(question) }
        (LocalToolMemory.current ?: memory).Keep(name, { !session.state.value.isOver(name) }, tool)
    }

    @Composable
    private fun phoneBack(overlay: Overlay) =
        // Under an open call the question waits: back belongs to the call.
        BackHandler(enabled = !overlay.pinned && LocalCallPlace.current?.open != true) {
            val state = mount.controller.state
            if (state.modal === overlay) back(PhoneReducer.backTarget(state))
        }
}
