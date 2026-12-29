package studio.ui.phone

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.PictureFacts.Field
import studio.ui.kit.StudioTheme
import studio.ui.phone.media.SheetAnswers
import kotlin.test.assertEquals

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

    private companion object {
        const val AFTER_DOUBLE_TAP = 30
    }
}
