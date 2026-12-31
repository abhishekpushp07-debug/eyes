package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.kernel.AssetId
import studio.script.model.ir.Body
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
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

    /** His line does not stand ready over the list. It does as soon as he is in the conversation, also by way of the home screen. */
    @Test
    fun theStoryGoesOnWhenHeHasPutThePagesAway() =
        both {
            for (way in listOf(emptyList(), listOf(null))) {
                Walk(it, list = true, then = "Seen it?").answers {
                    holds(HEADER)
                        .opens(CONTACT)
                        .opens(SHARED)
                        .opens(BUBBLE)
                        .opens(INFO)
                        .leaves(way)
                }
            }
        }

    /** What he read was the answer, and somebody writes at once. The picture stays before his eyes until he puts it away. */
    @Test
    fun thePictureStaysOpenWhenTheStoryGoesOnBehindIt() =
        both {
            Walk(it, then = "Seen it?").answers {
                opens(HEADER)
                    .opens(SHARED)
                    .opens(BUBBLE)
                    .opens(INFO)
                    .stays(INFO)
            }
        }

    /** The smallest phone and the largest letters. What he presses must still lie on the glass. */
    @Test
    @Config(qualifiers = "w360dp-h568dp-mdpi")
    fun theSameRoadsOnASmallPhoneWithTheLargestLetters() =
        both {
            // The panels are windows of their own and take their letters from the phone.
            RuntimeEnvironment.setFontScale(2f)
            Walk(it, glass = SMALL).answers { opens(BUBBLE).opens(INFO) }
            Walk(it, glass = SMALL).answers { holds(BUBBLE).opens(SHEET) }
            Walk(it, glass = SMALL).answers { opens(HEADER).opens(SHARED).opens(BUBBLE).opens(INFO) }
        }

    private fun both(road: (Target) -> Unit) = listOf(panel, wide).forEach(road)

    private class Walk(
        private val wants: Target,
        private val set: Boolean = false,
        private val list: Boolean = false,
        private val then: String? = null,
        private val glass: ChatViewport = ChatViewport(),
    ) {
        private val episode = MediaSessionFixture(mixedAlbum = set)
        private lateinit var view: ComposeView
        private var stands: String? = null
        private var left: List<Ctx?>? = null

        fun answers(road: Walk.() -> Unit) =
            take(road) { time ->
                assertNull(time.director.state.value.interaction, "Nobody heard that he read it, and it wants $wants")
                // Over the list no conversation stands ready to go on.
                val ready = time.director.state.value.director.ready
                if (!list) assertEquals("Continue", ready?.text)
                left?.let { time.goesOn(it) }
                val rows =
                    time.director.state.value.view
                        .items(episode.context)
                then?.let { assertTrue(it in rows.toString(), "control: nobody wrote") }
                stands?.let { assertTrue(sees(it), "It closed under his eyes") }
            }

        fun staysAsked(road: Walk.() -> Unit) =
            take(road) { time ->
                assertNotNull(time.director.state.value.interaction, "That was not what the story asked for")
                assertNull(time.director.state.value.lastRejection)
            }

        fun opens(label: String) = press(label, SemanticsActions.OnClick)

        /** It is still there when the story has gone on. */
        fun stays(label: String) = apply { stands = label }

        /** He puts every page away and goes [way] into the conversation. */
        fun leaves(way: List<Ctx?>) = apply { left = way }

        private fun atTheList() =
            popupNodes(view).none { SemanticsActions.OnClick in it.config } &&
                view.mediaNodes(merged = true).any { node ->
                    SemanticsActions.OnLongClick in node.config && node.said().any { HEADER in it }
                }

        private fun MediaSession.goesOn(way: List<Ctx?>) {
            repeat(PAGES) {
                if (atTheList()) return@repeat
                (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
                settle()
            }
            assertTrue(atTheList(), "He is not at the list, but at ${view.mediaLabels(merged = true)}")
            for (place in way + episode.context) {
                val waits = director.state.value.director
                assertNull(waits.ready)
                assertTrue(
                    waits.notices.any { it.context == episode.context },
                    "Nothing calls him into the conversation",
                )
                director.intent(Intent.Focus(place))
                advanceUntilIdle()
            }
            for (line in listOf("Continue", "Next")) {
                assertEquals(
                    line,
                    director.state.value.director.ready
                        ?.text,
                    "He stands still for good",
                )
                director.intent(Intent.Play(Input.Send))
                advanceUntilIdle()
            }
            assertNull(director.state.value.lastRejection)
        }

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
                withConversation(glass, {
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

        private fun pack(): EpisodePack {
            val pack = episode.pictureAction("wide", details = PictureDetails(device = "Camera B"), wants = wants)
            val line =
                pack.ops
                    .filterIsInstance<Op.Say>()
                    .first()
                    .copy(body = Body.Text(then ?: return pack))
            val at = pack.ops.indexOfFirst { it is Op.Ask }.inc()
            val ops = pack.ops.take(at) + line + pack.ops.drop(at)
            return EpisodePack(
                pack.header,
                ops,
                pack.interactions,
            ).withAssets(false, pack.header.assetRefs).withHashes()
        }

        private fun sees(label: String) = popupNodes(view).any { node -> node.said().any { label in it } }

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
        val SMALL = ChatViewport(360, 568, 2f)

        /** The panel, the picture, the pictures of the chat and the page about it. */
        const val PAGES = 4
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
