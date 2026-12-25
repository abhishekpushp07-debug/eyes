package studio.apps.chat

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The photo is opened as the player opens it, in the installed conversation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ViewerSaveTest {
    private val episode = MediaSessionFixture()

    @Test
    fun theButtonSaysThatThePhotoIsSaved() {
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val host =
                episode.cast.threads
                    .single()
                    .host
            withConversation(content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(host, episode.thread), graph.host) }
            }) { view ->
                view.settleChat(FRAMES)
                val photo = view.chatNodes().first { it.config.contains(SemanticsActions.OnLongClick) }
                assertTrue(assertNotNull(photo.config[SemanticsActions.OnClick].action)())
                view.settleChat(FRAMES)
                val viewer = assertNotNull(assertNotNull(ShadowDialog.getLatestDialog()).window).decorView
                val button = assertNotNull(viewer.button("Save as Evidence"))
                assertNull(viewer.button("Saved as Evidence"))
                assertTrue(assertNotNull(button.config[SemanticsActions.OnClick].action)())
                time.advanceUntilIdle()
                view.settleChat(FRAMES)
                assertNull(viewer.button("Save as Evidence"))
                val saved = assertNotNull(viewer.button("Saved as Evidence"))
                assertNull(saved.config.getOrNull(SemanticsActions.OnClick), "It can be saved twice")
                assertEquals(listOf("ui.pin"), graph.cues)
            }
            graph.host.close()
        }
    }

    private fun View.button(words: String): SemanticsNode? {
        val root = assertNotNull(compose())
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(true).singleOrNull { node ->
            words in
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }
        }
    }

    private fun View.compose(): RootForTest? {
        if (this is RootForTest) return this
        if (this !is ViewGroup) return null
        return (FIRST until childCount).firstNotNullOfOrNull { getChildAt(it).compose() }
    }

    private companion object {
        const val FIRST = 0
        const val FRAMES = 24
    }
}
