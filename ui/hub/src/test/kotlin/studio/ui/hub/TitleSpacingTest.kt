package studio.ui.hub

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.script.model.CatalogEntry
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.Dimens
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class TitleSpacingTest {
    @Test
    fun aMissingParagraphAndAgeNoteLeaveOnlyOneGapBeforePlay() {
        val entry = sampleTitle().entry
        val title =
            HubTitle(
                CatalogEntry(
                    entry.id,
                    entry.name,
                    entry.version,
                    "",
                    null,
                    entry.seasons,
                    entry.engineApi,
                    contentNote = " ",
                ),
            )
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent { StudioTheme { TitlePage(title, {}, {}, {}, null, {}) } }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, WIDTH, HEIGHT)
            val root = (view.getChildAt(ZERO) as ViewRootForTest).semanticsOwner.rootSemanticsNode
            val name = assertNotNull(root.label(entry.name))
            val play = assertNotNull(root.label("Play"))
            assertEquals(Dimens.space12.value, play.boundsInRoot.top - name.boundsInRoot.bottom)
        }
    }

    private fun SemanticsNode.label(text: String): SemanticsNode? {
        if (config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }) return this
        return children.firstNotNullOfOrNull { it.label(text) }
    }
}

private const val ZERO = 0
private const val WIDTH = 360
private const val HEIGHT = 640
