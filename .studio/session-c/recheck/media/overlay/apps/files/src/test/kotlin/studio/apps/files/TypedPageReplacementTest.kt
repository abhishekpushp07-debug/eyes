package studio.apps.files

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentLineIndex
import studio.apps.files.doc.DocumentLineText
import studio.apps.files.doc.PageMargins
import studio.apps.files.doc.ParagraphNumbering
import studio.apps.files.doc.TemplateAlias
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.typedPageView
import java.time.Duration
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Synthetic paper size, frame clock and zoom levels.
class TypedPageReplacementTest {
    private val paper = Color(0xFFFFF2CE)
    private val clock = BroadcastFrameClock()
    private var nanos = 0L
    private val plain = TypedPage(DocTemplates.resolve("plain"), listOf("Old page", "Old line"))
    private val page = mutableStateOf(plain)
    private val zoom = mutableStateOf(1f)
    private val alias =
        TemplateAlias("typewriter", PageMargins(0.2f, 0.08f, 0.08f, 0.08f), ParagraphNumbering.PERIOD, "Draft")
    private val typed =
        TypedPage(
            DocTemplates.resolve("custom", mapOf("custom" to alias)),
            listOf("North\r\nSouth", "Café", "Repeat", "Repeat", "Now", "End"),
        )

    @Test
    fun replacementUpdatesEveryVisibleLineAndTheUnnumberedSelectionTextAtBothZooms() {
        mounted { view ->
            assertLines(view, listOf("Old page", "Old line"))
            page.value = typed
            for (level in listOf(1f, 2f)) {
                zoom.value = level
                val lines = listOf("North", "South", "Café", "Repeat", "Repeat", "Now", "End")
                assertLines(view, lines)
                val actual = allText(view)
                assertTrue("Draft" in actual)
                assertFalse(actual.any { "Old" in it })
                assertTrue("1. North" in actual && "South" in actual)
                assertTrue("3. Repeat" in actual && "4. Repeat" in actual && "6. End" in actual)
            }
            page.value = plain
            zoom.value = Float.NaN
            assertLines(view, listOf("Old page", "Old line"))
            assertEquals(listOf("Old page", "Old line"), allText(view))
        }
    }

    @Test
    fun a4PaperAndAliasMarginsAreStableAcrossZoomAndReplacement() {
        mounted { view ->
            assertPageExtent(view)
            val initial = lineNodes(view).first().boundsInRoot.left
            page.value = typed
            assertPageExtent(view)
            val inset = lineNodes(view).first().boundsInRoot.left
            assertTrue(inset > initial)
            assertEquals(72f, inset, 1f)
            zoom.value = 2f
            layout(view)
            assertEquals(2f * inset, lineNodes(view).first().boundsInRoot.left, 1f)
            page.value = plain
            zoom.value = Float.POSITIVE_INFINITY
            assertPageExtent(view)
            assertEquals(initial, lineNodes(view).first().boundsInRoot.left, 1f)
        }
    }

    private fun assertPageExtent(view: ComposeView) {
        layout(view)
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        try {
            view.draw(Canvas(bitmap))
            val height = (view.width / TypedPage.ASPECT).roundToInt()
            assertEquals(paper.toArgb(), bitmap.getPixel(1, 1))
            assertEquals(paper.toArgb(), bitmap.getPixel(view.width - 2, height - 2))
            assertFalse(paper.toArgb() == bitmap.getPixel(1, height + 1))
        } finally {
            bitmap.recycle()
        }
    }

    private fun assertLines(
        view: ComposeView,
        expected: List<String>,
    ) {
        layout(view)
        val nodes = lineNodes(view)
        assertEquals(expected.indices.toList(), nodes.map { it.config[DocumentLineIndex] })
        assertEquals(expected, nodes.map { it.config[DocumentLineText] })
    }

    private fun lineNodes(view: ComposeView): List<SemanticsNode> =
        nodes(view)
            .filter { it.config.getOrNull(DocumentLineIndex) != null }
            .sortedBy { it.config[DocumentLineIndex] }

    private fun allText(view: ComposeView): List<String> =
        nodes(view)
            .sortedBy { it.boundsInRoot.top }
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .map { it.text }

    private fun nodes(view: ComposeView) =
        (view.getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(false)

    private fun layout(view: ComposeView) {
        repeat(4) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
            nanos += 16_000_000L
            clock.sendFrame(nanos)
            shadowOf(Looper.getMainLooper()).idle()
        }
        view.requestLayout()
        view.measure(
            MeasureSpec.makeMeasureSpec(360, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(640, MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, 360, 640)
        (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
    }

    private fun mounted(check: (ComposeView) -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val scope = CoroutineScope(Dispatchers.Main.immediate + clock)
            val recomposer = Recomposer(scope.coroutineContext)
            scope.launch { recomposer.runRecomposeAndApplyChanges() }
            val view = ComposeView(owner.get())
            try {
                view.setParentCompositionContext(recomposer)
                owner.get().setContentView(view, android.view.ViewGroup.LayoutParams(360, 640))
                view.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, 1.3f)) {
                        Box(Modifier.fillMaxSize()) {
                            typedPageView(page.value, paper, Color.Black, zoom = zoom.value)
                        }
                    }
                }
                check(view)
            } finally {
                view.disposeComposition()
                recomposer.cancel()
                scope.cancel()
            }
        }
    }
}
