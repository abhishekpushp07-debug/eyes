package studio.ui.settings

import android.view.View.MeasureSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SettingsRowTest {
    private val frames = ViewFrames()

    @Test
    fun aRowFromOutsideStandsInTheSettingsAndAnswersATap() {
        val tapped = mutableListOf<String>()
        frames.mount { view ->
            view.setContent {
                StudioTheme {
                    val row = SettingsRow("Sample row", "Opens a page.", "Open") { tapped += "row" }
                    CompositionLocalProvider(LocalSettingsRows provides LocalSettingsRows.current.adding(row)) {
                        SettingsScreen(HubSettings(), persistentListOf(), {}, {}, {})
                    }
                }
            }
            val shown =
                view.controls().single { node ->
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .any { it.text == "Sample row" } &&
                        SemanticsActions.OnClick in node.config
                }
            val click = checkNotNull(shown.config.getOrNull(SemanticsActions.OnClick)?.action)
            assertTrue(click())
            assertEquals(listOf("row"), tapped)
        }
    }

    private fun ComposeView.controls() =
        run {
            frames.advance(FRAME)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(ORIGIN, ORIGIN, WIDTH, HEIGHT)
            (getChildAt(ORIGIN) as ViewRootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        }

    private companion object {
        const val ORIGIN = 0
        const val WIDTH = 412
        const val HEIGHT = 1420
        const val FRAME = 32L
    }
}
