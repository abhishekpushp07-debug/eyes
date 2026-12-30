package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.kernel.AssetId
import studio.script.model.ir.Details
import studio.script.model.ir.OpContext
import studio.script.model.ir.PictureDetails
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The story waits until he has read what a picture says about itself. In a chat many roads lead there, and whichever he
 * takes, he has read it. `details(file(x))` is that reading, and `file(x)` is heard on the same roads.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // How many frames he waits.
class DetailsRoadsTest {
    private val wide = Target.File(AssetId("wide"))
    private val panel = Details(wide)

    @Test
    fun thePictureInItsMessage() = both { Walk(it).answers { opens(BUBBLE).opens(INFO) } }

    @Test
    fun onePictureOfASet() = both { Walk(it, set = true).answers { opens(SECOND).opens(INFO) } }

    /** The first picture of the set has details too, and nobody asked for them. */
    @Test
    fun anotherPictureOfTheSetIsNotAnAnswer() = both { Walk(it, set = true).staysAsked { opens(FIRST).opens(INFO) } }

    @Test
    fun theSheetOfItsMessage() = both { Walk(it).answers { holds(BUBBLE).opens(SHEET) } }

    @Test
    fun thePicturesOfTheChat() = both { Walk(it).answers { opens(HEADER).opens(SHARED).opens(BUBBLE).opens(INFO) } }

    /** The page about a contact opens over the list as well, and then he stands in no conversation. */
    @Test
    fun thePicturesOfTheChatFromTheList() =
        both {
            Walk(it, list = true).answers {
                holds(HEADER)
                    .opens(CONTACT)
                    .opens(SHARED)
                    .opens(BUBBLE)
                    .opens(INFO)
            }
        }

    private fun both(road: (Target) -> Unit) = listOf(panel, wide).forEach(road)

    private class Walk(
        private val wants: Target,
        private val set: Boolean = false,
        private val list: Boolean = false,
    ) {
        private val episode = MediaSessionFixture(mixedAlbum = set)
        private lateinit var view: ComposeView

        fun answers(road: Walk.() -> Unit) =
            take(road) { time ->
                assertNull(time.director.state.value.interaction, "Nobody heard that he read it, and it wants $wants")
                // Over the list no conversation stands ready to go on.
                val ready = time.director.state.value.director.ready
                if (!list) assertEquals("Continue", ready?.text)
            }

        fun staysAsked(road: Walk.() -> Unit) =
            take(road) { time ->
                assertNotNull(time.director.state.value.interaction, "That was not what the story asked for")
                assertNull(time.director.state.value.lastRejection)
            }

        fun opens(label: String) = press(label, SemanticsActions.OnClick)

        fun holds(label: String) = press(label, SemanticsActions.OnLongClick)

        private fun take(
            road: Walk.() -> Unit,
            check: (MediaSession) -> Unit,
        ) {
            val asks = pack()
            val host =
                episode.cast.threads
                    .single()
                    .host
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            episode.playing(asks).use { time ->
                episode.unlock(time)
                if (list) time.director.intent(Intent.Focus(OpContext.InApp(host)))
                time.advanceUntilIdle()
                assertNotNull(time.director.state.value.interaction, "The question is not asked")
                val graph = InstalledChat(time.director, episode.title, asks)
                val route = AppRoute(host, episode.thread.takeIf { !list })
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, graph.host) }
                }) { chat ->
                    view = chat
                    settle()
                    road()
                    time.advanceUntilIdle()
                    settle()
                    check(time)
                }
                graph.host.close()
            }
        }

        private fun pack() = episode.pictureAction("wide", details = PictureDetails(device = "Camera B"), wants = wants)

        private fun press(
            label: String,
            key: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>,
        ): Walk {
            // The newest window is the one he sees.
            val seen = popupNodes(view).reversed() + view.mediaNodes(merged = true)
            val there = seen.filter { key in it.config && !it.boundsInRoot.isEmpty }
            val node = there.firstOrNull { node -> node.said().any { label in it } }
            assertNotNull(node, "Nothing to press: $label in ${there.map { it.said() }}")
            assertTrue(node.config[key].action?.invoke() == true, "It does not answer: $label")
            settle()
            return this
        }

        private fun settle() {
            view.settleChat(48)
            view.layoutChat()
        }

        private fun SemanticsNode.said(): List<String> =
            config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    }

    private companion object {
        const val BUBBLE = "Blue sky"
        const val FIRST = "real"
        const val SECOND = "PLACEHOLDER"
        const val INFO = "Info"
        const val SHEET = "Message info"
        const val HEADER = "Studio"
        const val CONTACT = "Conversation info"
        const val SHARED = "Shared media"
    }
}
