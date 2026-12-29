package studio.apps.files.record

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.Words
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.RecordKind
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Half hours of a day and places on the glass.
internal class RecordScreenTest {
    private val frames = ViewFrames()
    private val sent = mutableListOf<Target>()
    private val rows = List(48) { entry("${StoryClock(it * 30).format()} | ${99 - it} %") }.toPersistentList()

    @Test
    fun `a finger on the drawing goes to the row and the row is the answer`() =
        opened(RecordKind.BATTERY) {
            assertFalse("60 %" in texts(), "The list begins at the top")
            val drawing =
                nodes().single {
                    DRAWN in
                        it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            val place = drawing.boundsInRoot.run { Offset(left + 16 + (width - 32) * 1_175 / 1_440, top + 40) }
            ViewHand(this).tap(place)
            frames.advance(400)
            assertTrue("60 %" in texts(), "19:30 is the nearest row to 19:35")
            assertEquals(listOf("19:30", "19:30"), texts().filter { it == "19:30" })
            press("Use as answer")
            assertEquals(emptyList(), sent, "Every answer is asked back")
            frames.advance(900)
            press("Confirm")
            assertEquals(listOf<Target>(LogRowTarget(AssetId("desk"), 40)), sent)
        }

    @Test
    fun `a register of no kind is the plain table`() =
        opened(kind = null) {
            assertTrue("99 %" in texts())
            assertTrue(nodes().none { DRAWN in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() })
        }

    private fun opened(
        kind: RecordKind?,
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        view.setContent {
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    logScreen(
                        AssetId("desk"),
                        rows,
                        LogFace(persistentListOf("Time", "Level"), kind),
                        LogAnswers(row = { sent += it }),
                    )
                }
            }
        }
        frames.advance(200)
        (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
        view.play()
    }

    private fun ComposeView.nodes() =
        (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)

    private fun ComposeView.texts() =
        nodes().flatMap { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }
        }

    private fun ComposeView.press(label: String) {
        val all = (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        val button =
            all.single { node ->
                SemanticsActions.OnClick in node.config &&
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .any { it.text == label }
            }
        assertEquals(true, button.config[SemanticsActions.OnClick].action?.invoke())
        frames.advance(200)
    }

    private companion object {
        const val DRAWN = "Drawn on the hours of the day. The rows below say all of it."
    }
}
