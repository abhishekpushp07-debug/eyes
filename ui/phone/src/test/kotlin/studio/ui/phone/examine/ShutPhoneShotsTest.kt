package studio.ui.phone.examine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asImageBitmap
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.shell.LocalPhoneSets
import studio.ui.phone.shell.PhoneSet
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shell.StoryPhone
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

/** What a player has in front of him when he takes a shut phone out of its bag, and when the story asks for its code. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // A small painting.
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

    /** The picture of its owner: a bright morning, on which the hour and the notice must still be read. */
    @Test
    fun wall() {
        val large = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)
        for (look in listOf(ShotConfig.PhoneSmall, large)) capture(look, asked = true, name = "shut-wall", morning)
    }

    private val morning by lazy {
        val picture =
            Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).run {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                val glass = Canvas(this)
                glass.drawColor(0xFFF6E3B4.toInt())
                glass.drawCircle(220f, 110f, 34f, paint.apply { color = 0xFFFFFFFF.toInt() })
                glass.drawRect(0f, 260f, 300f, 400f, paint.apply { color = 0xFF6E9C6A.toInt() })
                glass.drawRect(60f, 200f, 130f, 300f, paint.apply { color = 0xFFB5533C.toInt() })
                asImageBitmap()
            }
        PhoneSet({ picture }, ShellCueOverrides(emptyMap()), { picture })
    }

    private fun capture(
        look: ShotConfig,
        asked: Boolean,
        name: String = if (asked) "shut-asked" else "shut-laid-down",
        walls: PhoneSet? = null,
    ) {
        val sample = ShutSample()
        sample.session().use { time ->
            time.advanceUntilIdle()
            for (step in if (asked) laidDown + question else laidDown) {
                time.director.intent(step)
                time.advanceUntilIdle()
            }
            val phone = sample.phone(time)
            Shot.capture(name, look) {
                StudioTheme(dark = look.dark, reduceMotion = true) {
                    CompositionLocalProvider(
                        LocalStudioLexicon provides Words.of("hi-Latn"),
                        LocalPhoneSets provides walls?.let { { _ -> it } },
                    ) {
                        examinedPhone(time.director, sample.title) { StoryPhone(phone, { null }, {}, {}) }
                    }
                }
            }
        }
    }
}
