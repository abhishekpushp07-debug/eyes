package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.story.PictureFacts
import studio.script.model.words.P58Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.phone.media.SheetAnswers
import studio.ui.phone.media.SheetOrigin
import studio.ui.phone.media.pictureSheet
import studio.ui.phone.media.pictureSheetState

private const val YEAR = 2031
private const val MONTH = 5
private const val DAY = 9
private const val NEXT_DAY = 10
private const val MADE = 1130
private const val SENT = 1300

private fun at(
    day: Int,
    minute: Int,
) = StoryInstant(StoryDate(YEAR, MONTH, day), StoryClock(minute))

internal val everyLine =
    PictureFacts(at(DAY, MADE), at(NEXT_DAY, SENT), device = "Rear camera", place = "Gate 2", edited = false)

/** The sheet as the photos app and the chat show it, over an empty page. */
@Composable
internal fun PictureSheetOnScreen(
    facts: PictureFacts,
    answers: SheetAnswers,
    language: String = "en",
) {
    val words = Words.of(language)
    val origins = if (facts == everyLine) listOf(SheetOrigin("Message from Jo") {}) else emptyList()
    val state = pictureSheetState(facts, words, origins)
    CompositionLocalProvider(LocalStudioLexicon provides words) {
        val sheet = BottomSheet(words.text(P58Words.DETAILS)) { pictureSheet(state, answers = answers) }
        OverlayHost(sheet, {}) { Box(Modifier.fillMaxSize()) }
    }
}
