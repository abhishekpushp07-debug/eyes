package studio.apps.files.record

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.apps.files.log.withMatch
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.Words
import studio.script.model.story.RecordKind
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Five cars on a phone that lies on its side: the drawing is taller than half of the screen, and the rows are the proof. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w640dp-h360dp-mdpi")
@Suppress("MagicNumber") // Half hours of a day, sizes of type and places on the glass.
internal class RecordWideTest {
    private val frames = ViewFrames()
    private val rows = List(48) { entry("${StoryClock(it * 30).format()} | Car ${it % 5}") }.toPersistentList()

    @Test
    fun `one scroll leaves the drawing behind and the rows have the screen`() {
        for (scale in listOf(1f, 1.5f, 2f)) {
            opened(scale) {
                assertTrue(drawing() != null, "It begins with the drawing")
                if (scale == 1f) assertTrue(rows().isNotEmpty(), "and with a row below it")
                scroll()
                assertTrue(rows().size >= 3, "${rows().size} rows after one scroll at $scale")
            }
        }
    }

    @Test
    fun `a row that was asked for lies under the headings, and the drawing is out of the way`() {
        for (scale in listOf(1f, 1.5f, 2f)) {
            opened(scale, rows.withMatch(31)) {
                assertEquals("15:00", rows().first(), "found by the search, at $scale")
                assertEquals(null, drawing())
            }
            opened(scale) {
                // The last of five lanes begins below the screen in large type. The first one is always there.
                val drawing = checkNotNull(drawing()).boundsInRoot
                val place = drawing.run { Offset(left + 16 + (width - 32) * 1_055 / 1_440, top + 24) }
                ViewHand(this).tap(place)
                frames.advance(400)
                assertTrue("17:30" in rows(), "pressed in the drawing, at $scale: ${rows()}")
            }
        }
    }

    private fun opened(
        scale: Float,
        entries: ImmutableList<LogEntry> = rows,
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        view.setContent {
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of("en"),
                    LocalDensity provides Density(1f, scale),
                ) {
                    logScreen(AssetId("desk"), entries, LogFace(persistentListOf("Time", "Car"), RecordKind.CARS))
                }
            }
        }
        frames.advance(200)
        view.play()
    }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        val root = getChildAt(0) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun ComposeView.drawing() =
        nodes().firstOrNull { node ->
            node.config
                .getOrNull(SemanticsProperties.ContentDescription)
                .orEmpty()
                .any { it.startsWith("Drawn") }
        }

    /** The rows that can be read from top to bottom, by their time. The headings may cover one that lies below them. */
    private fun ComposeView.rows(): List<String> {
        val nodes = nodes()
        val headings = nodes.single { "Time" in it.texts() }.boundsInRoot.bottom
        return nodes
            .filter { node -> SemanticsActions.OnClick in node.config && node.texts().any { it.startsWith("Car") } }
            .filter { it.positionInRoot.y >= headings && it.positionInRoot.y + it.size.height <= height }
            .map { it.texts().first() }
    }

    /** As far as one finger goes, from the bottom of the list to its top. */
    private fun ComposeView.scroll() {
        val list = nodes().first { SemanticsActions.ScrollBy in it.config }
        assertEquals(true, list.config[SemanticsActions.ScrollBy].action?.invoke(0f, list.size.height.toFloat()))
        frames.advance(800)
    }
}
