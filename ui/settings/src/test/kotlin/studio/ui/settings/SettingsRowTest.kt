package studio.ui.settings

import android.view.View.MeasureSpec
import androidx.compose.runtime.Composable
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
            assertTrue(view.tap("Sample row"))
            assertEquals(listOf("row"), tapped)
        }
    }

    /** Two phases frame the library, one inside the other, and each adds its own line. */
    @Test
    fun rowsFromTwoFramesStandTogetherAndEachAnswersItsOwnTap() {
        val tapped = mutableListOf<String>()
        frames.mount { view ->
            view.setContent {
                StudioTheme {
                    AddedRow("Outer row", tapped::add) {
                        AddedRow("Inner row", tapped::add) {
                            SettingsScreen(HubSettings(), persistentListOf(), {}, {}, {})
                        }
                    }
                }
            }
            for (name in listOf("Outer row", "Inner row")) assertTrue(view.tap(name))
            assertEquals(listOf("Outer row", "Inner row"), tapped)
        }
    }

    @Composable
    private fun AddedRow(
        name: String,
        onTap: (String) -> Unit,
        content: @Composable () -> Unit,
    ) {
        val row = SettingsRow(name, "Opens a page.", "Open") { onTap(name) }
        CompositionLocalProvider(LocalSettingsRows provides LocalSettingsRows.current.adding(row), content)
    }

    private fun ComposeView.tap(name: String): Boolean {
        val shown =
            controls().single { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text == name } &&
                    SemanticsActions.OnClick in node.config
            }
        return checkNotNull(shown.config.getOrNull(SemanticsActions.OnClick)?.action)()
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
