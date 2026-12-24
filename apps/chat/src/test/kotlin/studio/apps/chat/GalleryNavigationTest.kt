package studio.apps.chat

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class GalleryNavigationTest {
    @Test
    fun openingTheSharedGalleryAndReturningFromTheViewerJumpsToTheRevealedPhotoOnce() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val owner = time.director
            val item =
                owner.state.value.view
                    .items(episode.context)
                    .single()
            val graph = InstalledChat(owner, episode.title, episode.pack)
            val routes = RecordingDestinations(graph)
            val host = SessionPhoneHost(owner, episode.title, routes, graph.services) {}
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val route =
                AppRoute(
                    episode.cast.threads
                        .single()
                        .host,
                    episode.thread,
                )
            withConversation(content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(route, host) }
            }) { view ->
                view.openTile()
                view.settleChat(FRAMES)
                val dialog = assertNotNull(ShadowDialog.getLatestDialog())
                assertTrue(dialog.isShowing)
                val jump = assertNotNull(dialog.window).decorView.jump()
                assertTrue(jump())
                if (jump()) view.layoutChat()
                view.settleChat(FRAMES)
                view.layoutChat()
                assertFalse(dialog.isShowing)
                assertEquals(listOf(AppRoute(route.app, episode.thread, item.seq.toLong())), routes.opened)
                assertFalse(view.chatNodes().any { it.config.contains(SemanticsActions.Dismiss) })
            }
        }
    }

    private fun ComposeView.openTile() {
        openSharedMedia()
        val tile =
            mediaNodes(merged = true).single {
                it.chatLabel()?.contains("Blue sky") == true && it.config.contains(SemanticsActions.OnClick)
            }
        assertTrue(tile.config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private fun ComposeView.openSharedMedia() {
        settleChat(FRAMES)
        layoutChat()
        val header =
            chatNodes().first {
                it.config.contains(SemanticsProperties.Heading) && it.config.contains(SemanticsActions.OnClick)
            }
        assertTrue(header.config[SemanticsActions.OnClick].action?.invoke() == true)
        settleChat(FRAMES)
        layoutChat()
        SemanticDriver(this).tap("Shared media · 1")
        settleChat(FRAMES)
        layoutChat()
    }

    private fun View.compose(): RootForTest? {
        if (this is RootForTest) return this
        if (this !is ViewGroup) return null
        return (FIRST_CHILD until childCount).firstNotNullOfOrNull { getChildAt(it).compose() }
    }

    private fun View.jump(): () -> Boolean {
        val root = assertNotNull(compose())
        root.measureAndLayoutForTest()
        val jump =
            root.semanticsOwner.getAllSemanticsNodes(true).single { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Show in chat" } == true &&
                    node.config.contains(SemanticsActions.OnClick)
            }
        return assertNotNull(jump.config[SemanticsActions.OnClick].action)
    }

    private companion object {
        const val FIRST_CHILD = 0
        const val FRAMES = 24
    }
}
