package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.BottomSheet
import studio.ui.phone.shell.sceneQuestion
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import android.graphics.Color as AndroidColor

/** Two answers fit into the sheet over a scene, the third one does not. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SceneQuestionTest {
    @Test
    @Config(qualifiers = "mdpi")
    fun aQuestionInASceneSaysThatAnAnswerLiesBelowTheEdge() {
        val answers = mutableStateOf(FITTING)
        val sheet =
            BottomSheet("Options", required = true) {
                repeat(answers.value) { Spacer(Modifier.fillMaxWidth().height(ROW_DP.dp).background(Color.Black)) }
            }
        var ink = Color.Transparent.toArgb()
        withShell({
            StudioTheme(reduceMotion = true) {
                ink = Studio.colors.accent.toArgb()
                sceneQuestion(sheet) {}
            }
        }) { view ->
            view.settleShell(SETTLE)
            assertFalse(view.picture().marked(ink), "Everything is in view")
            answers.value++
            view.settleShell(SETTLE)
            assertTrue(view.picture().marked(ink))
            val list = view.shellNodes(unmerged = true).single { it.config.contains(SemanticsActions.ScrollBy) }
            assertTrue(list.config[SemanticsActions.ScrollBy].action?.invoke(STILL, view.height.toFloat()) == true)
            view.settleShell(SETTLE)
            assertFalse(view.picture().marked(ink), "The last answer is reached")
        }
    }

    /** The arrow in the middle of the lower edge. Its thin lines are blended with what lies below them. */
    private fun Bitmap.marked(ink: Int): Boolean {
        val parts = listOf(AndroidColor::red, AndroidColor::green, AndroidColor::blue)
        return (height - MARK_DP until height).any { y ->
            (width / HALF - MARK_DP..width / HALF + MARK_DP).any { x ->
                parts.all { part -> abs(part(getPixel(x, y)) - part(ink)) <= SHADE }
            }
        }
    }

    private fun ComposeView.picture(): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    private companion object {
        const val STILL = 0f
        const val FITTING = 2
        const val HALF = 2
        const val SETTLE = 32
        const val ROW_DP = 150
        const val MARK_DP = 20
        const val SHADE = 40
    }
}
