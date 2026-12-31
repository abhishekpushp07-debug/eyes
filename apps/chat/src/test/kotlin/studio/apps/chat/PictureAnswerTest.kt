package studio.apps.chat

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PictureDetails
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A question for a line of a picture's sheet, answered where the player has the picture: in the message. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class PictureAnswerTest {
    private val episode = MediaSessionFixture()
    private val wide = AssetId("wide")

    @Test
    fun theRightLineOfThePictureInAMessageAnswersTheStoryAndGivesTheChatFree() =
        asked { view, session, time ->
            view.confirm("Rear camera")
            // The window goes on the screen's own clock, and the story speaks after that.
            repeat(2) {
                time.advanceUntilIdle()
                view.settle()
            }
            assertNull(session.state.value.interaction, "The story has its answer")
            assertFalse(picture().isShowing, "The reply is told in the chat, and the picture lies over it")
        }

    @Test
    fun soItDoesAsAnActAndWithAToolThatLiesAside() {
        for ((present, tool) in listOf(Presentation.ACTION to null, Presentation.TOOL to "clock")) {
            asked(present, tool) { view, session, time ->
                view.confirm("Rear camera")
                time.advanceUntilIdle()
                assertNull(session.state.value.interaction, "$present $tool")
            }
        }
    }

    @Test
    fun aLineNobodyNamedIsSaidInTheWindowOfThePictureAndTheQuestionStays() =
        asked { view, session, _ ->
            val question = assertNotNull(session.state.value.interaction).index
            val hint = Lexicons.defaults.text(LexKeys.TOOL_MISS_DEFAULT)
            assertTrue(sheet().none { hint in it.said() })
            view.confirm("00:01")
            assertEquals(
                question,
                session.state.value.interaction
                    ?.index,
            )
            assertTrue(sheet().any { hint in it.said() }, "The shell lies under this window and nobody sees its hint")
            assertTrue(picture().isShowing)
        }

    private fun asked(
        present: Presentation = Presentation.TOOL,
        tool: String? = "search",
        check: (ComposeView, TitleSession, MediaSession) -> Unit,
    ) {
        val details = PictureDetails(StoryClock(1438), StoryClock(1), "Rear camera")
        val plain = episode.pictureAction("wide", StoryClock(2), details)
        val right = OptionDef("The camera", result = ChoiceResult.RIGHT, targets = listOf(DetailTarget(wide, "device")))
        val asked = InteractionDef(present, tool, Resolution.RETRY, "Whose?", null, listOf(right))
        val pack = EpisodePack(plain.header, plain.ops, listOf(asked)).withHashes()
        val host =
            episode.cast.threads
                .single()
                .host
        val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, pack)
            withConversation(content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(host, episode.thread), graph.host) }
            }) { view ->
                view.settle()
                val tile =
                    view.chatNodes().first {
                        it.config.contains(SemanticsActions.OnLongClick) && it.boundsInRoot.height > 140f
                    }
                assertTrue(assertNotNull(tile.config[SemanticsActions.OnClick].action).invoke())
                view.settle()
                view.press("Info")
                check(view, time.director, time)
            }
        }
    }

    /** The press on a line only offers. The story hears nothing before the second one. */
    private fun ComposeView.confirm(line: String) {
        press(line)
        settle()
        press("Confirm")
    }

    private fun ComposeView.press(label: String) {
        val button =
            sheet().filter { it.config.contains(SemanticsActions.OnClick) }.singleOrNull { node ->
                node.said().any {
                    label in
                        it
                }
            }
        assertTrue(
            assertNotNull(button, "Nothing to press: $label").config[SemanticsActions.OnClick].action?.invoke() == true,
        )
        settle()
    }

    private fun ComposeView.settle() {
        settleChat(48)
        layoutChat()
    }

    private fun SemanticsNode.said(): List<String> =
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    /** The picture lies in a window of its own. */
    private fun picture() = assertNotNull(ShadowDialog.getLatestDialog(), "The picture is not open")

    private fun sheet(): List<SemanticsNode> {
        val root = assertNotNull(assertNotNull(picture().window).decorView.root())
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun View.root(): RootForTest? =
        when (this) {
            is RootForTest -> this
            is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).root() }
            else -> null
        }
}
