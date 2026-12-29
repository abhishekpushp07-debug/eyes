package studio.ui.phone

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.PictureFacts
import studio.ui.kit.StudioTheme
import studio.ui.phone.media.SheetAnswers
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class PictureSheetShotsTest {
    private val question = SheetAnswers(answer = { true })

    @Test
    fun matrix() {
        val sizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
        val looks = sizes.flatMap { listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) }
        for (look in looks) {
            shot("full", look, everyLine)
            shot("silent", look, PictureFacts())
            shot("asked", look, everyLine.copy(place = null), question)
        }
    }

    @Test
    fun languages() {
        for (language in listOf("hi-Latn", "hi")) {
            shot("asked-$language", ShotConfig.PhoneSmall, everyLine.copy(place = null), question, language)
        }
    }

    private fun shot(
        name: String,
        look: ShotConfig,
        facts: PictureFacts,
        answers: SheetAnswers = SheetAnswers(),
        language: String = "en",
    ) = Shot.capture("picture-sheet-$name", look) {
        StudioTheme(dark = look.dark, reduceMotion = true) { PictureSheetOnScreen(facts, answers, language) }
    }
}
