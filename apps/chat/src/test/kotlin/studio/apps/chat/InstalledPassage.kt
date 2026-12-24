package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.script.model.ir.EpisodePack
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals

private const val SETTLE_FRAMES = 24
private const val INITIAL_FRAME_MS = 0L

/** Capture the installed conversation after the actual selector, theme and measured rows agree. */
internal fun InstalledChat.capturePassage(
    name: String,
    route: AppRoute,
    messages: Int,
    config: ShotConfig,
    inspect: (ComposeView) -> Unit,
) {
    val plugin = ChatPlugins.forTitle(host.title).single { it.kind == "chat" }
    val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
    lateinit var frame: Bitmap
    withConversation(viewport, {
        StudioTheme(dark = config.dark, reduceMotion = true) { plugin.Screen(route, host) }
    }) { view ->
        view.settleChat(SETTLE_FRAMES)
        view.layoutChat()
        val rows =
            view.chatNodes().filter {
                it.config.contains(SemanticsActions.OnLongClick) && !it.boundsInRoot.isEmpty
            }
        assertEquals(messages, rows.size)
        inspect(view)
        frame = view.captureChat()
    }
    frame.captureInstalled(name, config)
}

internal fun Bitmap.captureInstalled(
    name: String,
    config: ShotConfig,
) {
    try {
        val bitmap = asImageBitmap()
        Shot.capture(name, config) {
            Image(bitmap, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
    } finally {
        recycle()
    }
}

/** Hold the final player line so all earlier rows can be inspected in place. */
internal fun MediaSessionFixture.capturePassage(
    pack: EpisodePack,
    name: String,
    incomingCount: Int,
    inspect: (ComposeView) -> Unit,
) {
    playing(pack).use { time ->
        val owner = time.director
        owner.intent(Intent.SetPace(Pace.INSTANT))
        time.advance(INITIAL_FRAME_MS)
        val notice =
            owner.state.value.director.notices
                .last()
        owner.intent(Intent.Unlock(notice))
        owner.intent(Intent.Focus(context))
        time.advanceUntilIdle()
        val graph = InstalledChat(owner, title, pack)
        val route = AppRoute(cast.threads.single().host, thread)
        graph.capturePassage(name, route, incomingCount, ShotConfig.PhoneTall, inspect)
    }
}
