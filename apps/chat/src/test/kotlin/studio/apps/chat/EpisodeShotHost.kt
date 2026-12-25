package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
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
import kotlin.test.assertTrue

/** Freeze the published frame, keeping projection, title overrides and the installed route intact. */
internal class EpisodeShotHost(
    route: EpisodeListRoute = EpisodeListRoute(),
) : PhoneHost<Selectors, TitlePack, Intent, AppRoute, SurfaceRequest, Unit>,
    PhoneNavigator<AppRoute, SurfaceRequest> {
    private val episode = EpisodeListSession(route)
    private val frames = episode.play()
    private val frame = frames.getValue(ListMoment.SECOND_GROUP)
    private val current = MutableStateFlow(frame.state)
    override val title = route.title
    override val session = Selectors(current)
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

    fun captureList(
        config: ShotConfig,
        scene: ChatScene = ChatScene.GROUPS,
    ) {
        current.value =
            when (scene) {
                ChatScene.EARLY -> frames.getValue(ListMoment.FIRST_GROUP).state
                ChatScene.TYPING -> checkNotNull(episode.firstTyping)
                else -> frame.state
            }
        val thread =
            when (scene) {
                ChatScene.INFO -> first(ThreadKind.GROUP)
                ChatScene.CONTACT -> first(ThreadKind.CHAT)
                else -> null
            }
        try {
            captureReady("chat-list-${scene.name.lowercase()}", thread, config, scene)
        } finally {
            current.value = frame.state
        }
    }

    private fun ComposeView.verifyList(scene: ChatScene) {
        if (scene == ChatScene.INFO || scene == ChatScene.CONTACT) {
            val header =
                chatNodes().first {
                    it.config.contains(SemanticsProperties.Heading) && it.config.contains(SemanticsActions.OnClick)
                }
            assertTrue(
                header.config[SemanticsActions.OnClick].action?.invoke() == true,
                "The heading must open its info sheet",
            )
            settleChat()
            assertTrue(chatNodes().any { it.config.contains(SemanticsActions.Dismiss) }, "No open sheet for $scene")
        }
        val labels = chatTexts() + chatNodes().mapNotNull { it.chatLabel() }
        assertTrue(labels.none { it.contains("Contact 0") || it.contains("Member 3") })
        if (scene == ChatScene.TYPING) assertTrue(labels.any { ChatStrings(lex).typing in it })
    }

    private fun captureReady(
        name: String,
        thread: ThreadId?,
        config: ShotConfig,
        scene: ChatScene? = null,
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
            if (scene != null) view.verifyList(scene)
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
