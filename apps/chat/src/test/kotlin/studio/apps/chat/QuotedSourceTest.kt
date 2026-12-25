package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class QuotedSourceTest {
    @Test
    fun replyPreviewReturnsToItsVisiblePhotoOnceWithoutSending() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val owner = time.director
            val initial = owner.state.value
            val item = initial.view.items(episode.context).single()
            val graph = InstalledChat(owner, episode.title, episode.pack)
            val routes = RecordingDestinations(graph)
            val app =
                episode.cast.threads
                    .single()
                    .host
            val route = AppRoute(app, episode.thread)
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val config = ShotConfig.PhoneTall
            val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
            lateinit var frame: Bitmap
            SessionPhoneHost(owner, episode.title, routes, graph.services) {}.use { host ->
                withConversation(viewport, {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, host) }
                }) { view ->
                    view.openPreview()
                    frame = view.captureChat()
                    view.tapOnce()
                    assertEquals(listOf(route.copy(at = item.seq.toLong())), routes.opened)
                    assertEquals(initial, owner.state.value)
                }
            }
            frame.captureInstalled("timeline-quote", config)
        }
    }

    private fun ComposeView.openPreview() {
        settleChat(FRAMES)
        layoutChat()
        val actions = chatNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        val reply = actions.single { it.label == "Reply to this message" }
        assertTrue(reply.action())
        layoutChat()
    }

    private fun ComposeView.tapOnce() {
        val preview =
            chatNodes().single { node ->
                val role = node.config.getOrNull(SemanticsProperties.Role)
                val text = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                val hasSource = text.any { it.text == "Artist" } && text.any { "Blue sky" in it.text }
                role == Role.Button && hasSource && node.config.contains(SemanticsActions.OnClick)
            }
        val jump = assertNotNull(preview.config[SemanticsActions.OnClick].action)
        assertTrue(jump())
        layoutChat()
        assertFalse(jump())
    }

    private companion object {
        const val FRAMES = 24
    }
}
