package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.query.Selectors
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** Freeze the published frame, keeping projection, title overrides and the installed route intact. */
internal class EpisodeShotHost(
    route: EpisodeListRoute = EpisodeListRoute(),
) : PhoneHost<Selectors, TitlePack, Intent, AppRoute, SurfaceRequest, Unit>,
    PhoneNavigator<AppRoute, SurfaceRequest> {
    private val frame = EpisodeListSession(route).play().getValue(ListMoment.SECOND_GROUP)
    override val title = route.title
    override val session = Selectors(MutableStateFlow(frame.state))
    override val lex = route.words
    override val services = Unit
    override val nav get() = this
    private val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
    private val app = route.app
    private val threads = title.cast.threads.filter { it.host == app }

    /** The session flows publish after first composition. Capture the frame with measured message rows. */
    fun capture(
        scene: String,
        kind: ThreadKind,
        config: ShotConfig,
    ) = captureReady("timeline-${scene.lowercase()}", first(kind), config)

    fun captureList(config: ShotConfig) = captureReady("chat-list-groups", null, config)

    private fun captureReady(
        name: String,
        thread: ThreadId?,
        config: ShotConfig,
    ) {
        val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
        lateinit var frame: Bitmap
        withConversation(viewport, {
            StudioTheme(dark = config.dark, reduceMotion = true) { screen(thread) }
        }) { view ->
            view.layoutChat()
            check(
                view.chatNodes().any { it.config.contains(SemanticsActions.OnLongClick) && !it.boundsInRoot.isEmpty },
            ) {
                "No measured row on the $name screen"
            }
            frame = view.captureChat()
        }
        try {
            val bitmap = frame.asImageBitmap()
            Shot.capture(name, config) {
                Image(bitmap, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        } finally {
            frame.recycle()
        }
    }

    private fun first(kind: ThreadKind): ThreadId =
        threads
            .filter { it.kind == kind }
            .mapNotNull { thread ->
                val items = frame.state.view.items(OpContext.InThread(thread.id))
                items.firstOrNull { it is Item.Bubble && it.body is Body.Text }?.let { it.seq to thread.id }
            }.minBy { it.first }
            .second

    @Composable
    fun screen(thread: ThreadId? = null) {
        plugin.Screen(AppRoute(app, thread), this)
    }

    override fun intent(intent: Intent) = Unit

    override fun cue(id: String) = Unit

    override fun push(route: AppRoute) = Unit

    override fun back() = Unit

    override fun home() = Unit

    override fun showSurface(request: SurfaceRequest) = Unit

    override fun open(
        app: AppId,
        route: AppRoute,
    ) = Unit
}
