package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class InstalledUnknownTest {
    @Test
    fun installedConversationShowsOneStripAndTwoInertControlsWithoutTheSenderName() {
        val episode = MediaSessionFixture(unknown = true)
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val route =
                AppRoute(
                    episode.cast.threads
                        .single()
                        .host,
                    episode.thread,
                )
            withConversation(content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(route, graph.host) }
            }) { view ->
                view.settleChat(FRAMES)
                view.layoutChat()
                assertEquals(listOf("Not in your contacts"), view.chatTexts().filter { it == "Not in your contacts" })
                assertTrue(view.mediaLabels().none { "Artist" in it })
                for (label in listOf("Block", "Add")) {
                    val action =
                        view.chatNodes().single { node ->
                            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
                        }
                    assertTrue(action.config.contains(SemanticsProperties.Disabled))
                    assertFalse(action.config.contains(SemanticsActions.OnClick))
                }
            }
        }
    }

    private companion object {
        const val FRAMES = 24
    }
}
