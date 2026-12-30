package studio.ui.phone.examine

import androidx.compose.runtime.CompositionLocalProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.shell.StoryPhone
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

/** What a player has in front of him when he takes a shut phone out of its bag, and when the story asks for its code. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class ShutPhoneShotsTest {
    private val laidDown = listOf(Intent.Unlock())

    /** He touches the glass, and the glass lets the question come without a page being opened. */
    private val question = listOf(Intent.Unlock(), Intent.Focus(chat), Intent.Focus(null))

    @Test
    fun matrix() {
        val sizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
        val looks = sizes.flatMap { listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) }
        for (look in looks) for (asked in listOf(false, true)) capture(look, asked)
    }

    private fun capture(
        look: ShotConfig,
        asked: Boolean,
    ) {
        val sample = ShutSample()
        sample.session().use { time ->
            time.advanceUntilIdle()
            for (step in if (asked) laidDown + question else laidDown) {
                time.director.intent(step)
                time.advanceUntilIdle()
            }
            val phone = sample.phone(time)
            Shot.capture(if (asked) "shut-asked" else "shut-laid-down", look) {
                StudioTheme(dark = look.dark, reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn")) {
                        examinedPhone(time.director, sample.title) { StoryPhone(phone, { null }, {}, {}) }
                    }
                }
            }
        }
    }
}
