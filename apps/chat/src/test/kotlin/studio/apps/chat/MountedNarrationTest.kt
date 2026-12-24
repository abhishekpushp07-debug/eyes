package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MountedNarrationTest {
    private val episode = MediaSessionFixture()
    private val thread = episode.cast.threads.single()
    private val text = listOf("First beat", "Second beat", "Third beat")
    private val pack =
        EpisodePack(
            episode.pack.header,
            listOf(episode.pack.ops.first(), Op.Narrate(text), episode.pack.ops[PLAYER], episode.pack.ops.last()),
        ).withAssets(false, emptyList()).withHashes()

    @Test
    fun mountedTimelineOnlyReleasesTheCurrentBeatAndRetiresTheHurryAction() {
        episode.playing(pack).use { time ->
            val session = time.director
            val title = episode.title
            time.advance(NOW)
            val graph = InstalledChat(session, title, pack)
            assertTrue(graph.host.attachedTo(session))
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            val route = AppRoute(thread.host, thread.id)
            val continueLabel = graph.host.lex.text(LexKeys.SCENE_ADVANCE)
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(episode.context))
            time.advance(title.manifest.pacing.bubbleGapMs)
            withConversation(content = {
                StudioTheme { plugin.Screen(route, graph.host) }
            }) { view ->
                view.layoutChat()
                assertEquals(text.take(ONE), view.visibleBeats())
                val retained = view.advance(continueLabel)
                time.advance(NOW)
                view.layoutChat()
                assertEquals(text.dropLast(ONE), view.visibleBeats())
                val handled = retained()
                time.advance(NOW)
                view.layoutChat()
                assertEquals(text.dropLast(ONE), view.visibleBeats(), "Stale action reported handled=$handled")
                view.advance(continueLabel)
                time.advance(NOW)
                view.layoutChat()
                assertEquals(text, view.visibleBeats())
                assertFalse(continueLabel in view.chatTexts())
                assertEquals(NONE, session.state.value.committedInputs)
            }
        }
    }

    private fun ComposeView.visibleBeats() = chatTexts().filter { it in text }

    private fun ComposeView.advance(label: String): () -> Boolean {
        val click =
            chatNodes()
                .mapNotNull { it.config.getOrNull(SemanticsActions.OnClick) }
                .single { it.label == label }
        val tap = checkNotNull(click.action)
        assertTrue(tap())
        return tap
    }

    private companion object {
        const val NOW = 0L
        const val NONE = 0
        const val ONE = 1
        const val PLAYER = 4
    }
}
