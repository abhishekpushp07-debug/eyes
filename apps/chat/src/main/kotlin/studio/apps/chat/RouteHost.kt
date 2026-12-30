package studio.apps.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.apps.chat.list.GroupMentions
import studio.apps.chat.live.ChatPlayback
import studio.engine.query.InteractionView
import studio.engine.query.Selectors
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator

internal typealias ChatHost = PhoneHost<Selectors, TitlePack, Intent, ChatRoute, *, *>

/** A host that knows the evening it shows, so what stands there now is already in the first frame. */
internal interface PlayedHost {
    val playback: ChatPlayback?
}

/** Thread navigation belongs to the shell. Info and media are sheets scoped to the current route. */
internal class RouteHost(
    private val source: AppPluginHost,
    private val app: AppId,
    private val sheet: (ChatRoute?) -> Unit,
) : PhoneHost<Selectors, TitlePack, Intent, ChatRoute, SurfaceRequest, Any?>,
    PhoneNavigator<ChatRoute, SurfaceRequest>,
    PlayedHost {
    override val playback get() = source.chatPlayback()
    val mentions by lazy(LazyThreadSafetyMode.NONE) { GroupMentions(source) }
    override val title get() = source.title
    override val lex get() = source.lex
    override val session get() = source.session
    override val services get() = source.services
    override val nav get() = this

    private var pending: CoroutineScope? = null

    // The shell changes stacks synchronously, before it removes the old list from composition.
    var listVisit by mutableStateOf(Any())
        private set

    fun acceptsRow(ui: CoroutineScope): Boolean = ui.isActive && pending !== ui

    /**
     * Only a deliberate tap on the row can fulfill a visible thread action, of a chat, a text message or an unknown number.
     * A group is answered where its page has been read to the end.
     */
    fun openThread(
        id: ThreadId,
        prompt: InteractionView?,
        ui: CoroutineScope,
        current: () -> Boolean,
    ) {
        if (!acceptsRow(ui)) return
        val target = Target.Thread(id)
        if (prompt?.present == Presentation.ACTION && target in prompt.actTargets && direct(id)) {
            actOnThread(target, prompt, ui, current)
        } else {
            push(ChatRoute.Thread(id))
        }
    }

    private fun direct(id: ThreadId): Boolean =
        title.cast.threads.any { it.id == id && it.host == app && it.kind in OPENED }

    private fun actOnThread(
        target: Target.Thread,
        prompt: InteractionView,
        ui: CoroutineScope,
        current: () -> Boolean,
    ) {
        val owner = source.chatPlayback()?.session ?: return
        val frame = owner.state.value
        if (frame.decisionContext == null || frame.interaction != prompt) return
        pending = ui
        owner.playFrom(frame, Input.Act(target)) { accepted, _ ->
            ui.launch {
                if (pending !== ui) return@launch
                pending = null
                // Input can commit after the player has covered or left this list.
                if (accepted && current() && owner.state.value.playback == frame.playback) {
                    push(ChatRoute.Thread(target.id))
                }
            }
        }
    }

    override fun intent(intent: Intent) = source.intent(intent)

    override fun cue(id: String) = source.cue(id)

    override fun open(
        app: AppId,
        route: ChatRoute,
    ) {
        val destination = destination(app, route) ?: return
        source.nav.open(destination.app, destination)
    }

    override fun push(route: ChatRoute) {
        when (route) {
            is ChatRoute.Thread, ChatRoute.List -> {
                val destination = destination(app, route) ?: return
                listVisit = Any()
                sheet(null)
                if (destination.app ==
                    app
                ) {
                    source.nav.push(destination)
                } else {
                    source.nav.open(destination.app, destination)
                }
            }

            is ChatRoute.Info, is ChatRoute.Media -> {
                sheet(route)
            }
        }
    }

    override fun back() = source.nav.back()

    override fun home() = source.nav.home()

    override fun showSurface(request: SurfaceRequest) = source.nav.showSurface(request)

    private fun destination(
        host: AppId,
        route: ChatRoute,
    ): AppRoute? {
        if (route !is ChatRoute.Thread) return AppRoute(host, route.threadOrNull())
        val thread = title.cast.threads.singleOrNull { it.id == route.threadId } ?: return null
        val view =
            source
                .chatPlayback()
                ?.session
                ?.state
                ?.value
                ?.view
        return thread.chatLinks(view).route(thread.id, route.at)?.asRoute()
    }
}

/** The compiler lets a writer ask for these, and for a group (ActionCheck). */
private val OPENED = setOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER)
