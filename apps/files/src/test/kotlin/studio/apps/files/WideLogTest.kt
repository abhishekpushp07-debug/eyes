package studio.apps.files

import android.view.View.MeasureSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.story.RecordKind
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WideLogTest {
    private val frames = ViewFrames()

    @Test
    fun theLastColumnAndItsHeadingPanTogetherOnANarrowScreen() =
        panned(kind = null) { nodes ->
            val heading = nodes.cell("Gate")
            val value = nodes.cell("West")
            assertTrue(value.width > ZERO && heading.width > ZERO)
            assertEquals(heading.left, value.left)
        }

    @Test
    fun theDrawingHasNoColumnsAndStandsStill() =
        panned(RecordKind.CARS) { nodes ->
            val said = SemanticsProperties.ContentDescription
            val drawing = nodes.single { !it.config.getOrNull(said).isNullOrEmpty() }
            assertEquals(ZERO.toFloat(), drawing.boundsInRoot.left)
            assertEquals(WIDTH.toFloat(), drawing.boundsInRoot.right)
        }

    /** The table lies at its right end. */
    private fun panned(
        kind: RecordKind?,
        check: (List<SemanticsNode>) -> Unit,
    ) {
        val id = AssetId("desk")
        val row = LogEntry(StoryClock(NOON), "Entry", persistentListOf("North", "Blue", "West"))
        val headers = persistentListOf("Time", "Action", "Desk", "Tag", "Gate")
        frames.mount { view ->
            view.setContent {
                CompositionLocalProvider(LocalDensity provides Density(SCALE, LARGE)) {
                    StudioTheme(dark = false) {
                        logScreen(id, persistentListOf(row), LogFace(headers, kind))
                    }
                }
            }
            val axis = SemanticsProperties.HorizontalScrollAxisRange
            val viewport = view.nodes().single { it.config.getOrNull(axis) != null }
            val range = viewport.config[axis]
            assertTrue(range.maxValue() > ZERO)
            val scroll = checkNotNull(viewport.config[SemanticsActions.ScrollBy].action)
            assertTrue(scroll(range.maxValue(), ZERO.toFloat()))
            frames.advance(SETTLE_MS)
            val nodes = view.nodes()
            assertTrue(range.value() > ZERO)
            check(nodes)
        }
    }

    private fun List<SemanticsNode>.cell(label: String) =
        single {
            it.config
                .getOrNull(SemanticsProperties.Text)
                ?.singleOrNull()
                ?.text == label
        }.boundsInRoot

    private fun ComposeView.nodes(): List<SemanticsNode> {
        frames.advance(FRAME_MS)
        measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
        )
        layout(ZERO, ZERO, WIDTH, HEIGHT)
        val root = getChildAt(ZERO) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(false)
    }

    private companion object {
        const val ZERO = 0
        const val NOON = 720
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAME_MS = 16L
        const val SETTLE_MS = 1000L
        const val SCALE = 1f
        const val LARGE = 1.3f
    }
}
