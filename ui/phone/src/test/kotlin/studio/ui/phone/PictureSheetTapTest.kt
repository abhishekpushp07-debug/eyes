package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.PictureFacts.Field
import studio.ui.kit.StudioTheme
import studio.ui.phone.media.SheetAnswers
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class PictureSheetTapTest {
    @Test
    fun aLineAnswersOnlyAfterItWasConfirmed() {
        val sent = mutableListOf<Field>()
        val answers = SheetAnswers(answer = sent::add)
        withShell({ StudioTheme(reduceMotion = true) { PictureSheetOnScreen(everyLine, answers) } }) { view ->
            view.tapShell("Made")
            assertEquals(emptyList(), sent.toList())
            view.settleShell(AFTER_DOUBLE_TAP)
            view.tapShell("Confirm")
            assertEquals(listOf(Field.MADE), sent.toList())
        }
    }

    /** The lowest phone and the largest letters: who touched a line sees where he confirms it. */
    @Test
    fun theWordThatConfirmsComesIntoSight() {
        withShell({
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(LocalDensity provides Density(MDPI, LARGEST)) {
                    Box(Modifier.requiredSize(WIDTH.dp, HEIGHT.dp)) {
                        PictureSheetOnScreen(everyLine, SheetAnswers(answer = { true }))
                    }
                }
            }
        }) { view ->
            view.tapShell("Made")
            view.settleShell(AFTER_DOUBLE_TAP)
            val confirm =
                view.shellNodes().single { node ->
                    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Confirm" } == true
                }
            assertTrue(confirm.boundsInRoot.height >= FINGER, "${confirm.boundsInRoot}")
        }
    }

    private companion object {
        const val MDPI = 1f
        const val LARGEST = 2f
        const val WIDTH = 360
        const val HEIGHT = 568
        const val FINGER = 48f
        const val AFTER_DOUBLE_TAP = 30
    }
}
