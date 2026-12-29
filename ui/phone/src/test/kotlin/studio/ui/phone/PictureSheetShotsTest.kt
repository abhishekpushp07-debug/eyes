package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.story.PictureFacts
import studio.script.model.story.PictureFacts.Field
import studio.script.model.words.P58Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.phone.media.SheetAnswers
import studio.ui.phone.media.SheetOrigin
import studio.ui.phone.media.pictureSheet
import studio.ui.phone.media.pictureSheetState
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Story days and minutes.
class PictureSheetShotsTest {
    private val day = StoryDate(2031, 5, 9)
    private val full =
        PictureFacts(
            made = StoryInstant(day, StoryClock(1130)),
            sent = StoryInstant(day.copy(day = 10), StoryClock(1300)),
            device = "Rear camera",
            place = "Gate 2",
            edited = false,
        )
    private val words = Words.of("en")

    @Composable
    private fun Sheet(
        facts: PictureFacts,
        answers: SheetAnswers,
    ) {
        val origins = if (facts == full) listOf(SheetOrigin("Message from Jo") {}) else emptyList()
        val state = pictureSheetState(facts, words, origins)
        CompositionLocalProvider(LocalStudioLexicon provides words) {
            val sheet = BottomSheet(words.text(P58Words.DETAILS)) { pictureSheet(state, answers = answers) }
            OverlayHost(sheet, {}) { Box(Modifier.fillMaxSize()) }
        }
    }

    @Test
    fun matrix() {
        val question = SheetAnswers(answer = { true })
        val sizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
        val looks = sizes.flatMap { listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) }
        for (look in looks) {
            val shots =
                listOf(
                    Triple("full", full, SheetAnswers()),
                    Triple("silent", PictureFacts(), SheetAnswers()),
                    Triple("asked", full.copy(place = null), question),
                )
            for ((name, facts, answers) in shots) {
                Shot.capture("picture-sheet-$name", look) {
                    StudioTheme(dark = look.dark, reduceMotion = true) { Sheet(facts, answers) }
                }
            }
        }
    }

    @Test
    fun aLineAnswersOnlyAfterItWasConfirmed() {
        val sent = mutableListOf<Field>()
        val answers = SheetAnswers(answer = sent::add)
        withShell({ StudioTheme(reduceMotion = true) { Sheet(full, answers) } }) { view ->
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
