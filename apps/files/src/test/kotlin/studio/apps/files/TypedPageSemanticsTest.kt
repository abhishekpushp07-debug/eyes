package studio.apps.files

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentLineIndex
import studio.apps.files.doc.DocumentLineText
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.TypedPagePreview
import studio.apps.files.doc.typedPageView
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class TypedPageSemanticsTest {
    @Test
    fun bothTemplatesExposeEachOriginalLineAtBothZoomLevels() {
        val text = listOf("One", "Two", "Three", "Four", "Five", "Six")
        for (template in listOf("plain", "typewriter")) {
            val page = TypedPage(DocTemplates.resolve(template), text)
            for (zoom in listOf(NORMAL, ZOOMED)) {
                val lines = labels { typedPageView(page, Color.White, Color.Black, zoom = zoom) }
                assertEquals(text.withIndex().associate { it.index to it.value }, lines)
            }
        }
    }

    @Test
    fun sheetExposesOnlyTheFirstTwoLinesAndNeverTheRestOfTheFile() {
        for (template in listOf("plain", "typewriter")) {
            val lines = labels { StudioTheme { TypedPagePreview(template, "First\r\nSecond\nHidden") } }
            assertEquals(mapOf(ORIGIN to "First", NEXT to "Second"), lines)
        }
        assertEquals(emptyMap(), labels { StudioTheme { TypedPagePreview("plain", "  ") } })
    }

    private fun labels(content: @Composable () -> Unit): Map<Int, String> =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent(content)
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ORIGIN, ORIGIN, WIDTH, HEIGHT)
            val root = view.getChildAt(ORIGIN) as RootForTest
            root.measureAndLayoutForTest()
            root.semanticsOwner
                .getAllSemanticsNodes(false)
                .mapNotNull { node ->
                    val index = node.config.getOrNull(DocumentLineIndex) ?: return@mapNotNull null
                    index to node.config[DocumentLineText]
                }.toMap()
        }

    private companion object {
        const val NORMAL = 1f
        const val ZOOMED = 2f
        const val ORIGIN = 0
        const val NEXT = 1
        const val WIDTH = 360
        const val HEIGHT = 640
    }
}
