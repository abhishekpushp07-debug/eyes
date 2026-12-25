package studio.ui.kit

import android.view.View.MeasureSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.ContactId
import studio.script.model.Contact
import studio.ui.kit.components.Avatar
import studio.ui.kit.components.Badge
import studio.ui.kit.components.Banner
import studio.ui.kit.components.GroupAvatar
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.kit.components.Pill
import studio.ui.kit.components.Toast
import studio.ui.kit.components.badgeLabel
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class SignalsShotsTest {
    @Test
    fun countsAndSystemLines() {
        assertEquals("99", badgeLabel(CAP))
        assertEquals("99+", badgeLabel(OVER_CAP))
        assertEquals("99+", badgeLabel(MANY))
        Shot.capture("signals", ShotConfig(WIDTH, HEIGHT, dark = true)) {
            StudioTheme {
                Column(
                    Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space12),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
                        Badge(ONE)
                        Badge(DOZEN)
                        Badge(MANY)
                    }
                    Pill("Yesterday")
                    Pill("Messages are private.\nOnly members of this group\ncan read or forward them.")
                    Toast("Copied to clipboard")
                }
            }
        }
    }

    @Test
    fun headsUpNotices() {
        Shot.capture("banners", ShotConfig(WIDTH, NOTICES, dark = true)) {
            StudioTheme {
                Column(
                    Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space12),
                    verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
                ) {
                    val size = Studio.dimens.space32
                    Banner({ Avatar(sender, size) }, "Mira", "Are you outside?", "Messages")
                    Banner({ GroupAvatar(size) }, "Chambers", "Ari sent a photo", "Messages")
                    Banner({ Avatar(files, size) }, "Download complete", "Minutes.pdf", "Files")
                    Banner({ Avatar(reminder, size) }, "Appointment", "Review the brief at noon", "Calendar")
                }
            }
        }
    }

    @Test
    fun longWarningsWrapOrUseAReadableCompactLabelAtLargeScale() {
        val sentence = "Settings couldn’t be saved. Try again."
        val compact = "Settings not saved"
        val wrapped = toastLayout(sentence, null, LARGE)
        assertEquals(sentence, wrapped.layoutInput.text.text)
        assertTrue(wrapped.lineCount > ONE)
        assertFalse(wrapped.hasVisualOverflow)

        val shortened = toastLayout(sentence, compact, LARGE)
        assertEquals(compact, shortened.layoutInput.text.text)
        assertEquals(ONE, shortened.lineCount)
        assertFalse(shortened.hasVisualOverflow)

        val standard = toastLayout(sentence, compact, STANDARD)
        assertEquals(sentence, standard.layoutInput.text.text)
        assertFalse(standard.hasVisualOverflow)
    }

    private fun toastLayout(
        text: String,
        compact: String?,
        scale: Float,
    ): TextLayoutResult {
        var result: TextLayoutResult? = null
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                CompositionLocalProvider(LocalTextLayoutAudit provides { result = it }) {
                    StudioTheme(textScale = scale) { Toast(text, compactText = compact) }
                }
            }
            view.measure(MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED)
            view.layout(ORIGIN, ORIGIN, WIDTH, view.measuredHeight)
            frames.advance(FRAME)
        }
        return checkNotNull(result)
    }

    private companion object {
        const val ONE = 1
        const val DOZEN = 12
        const val CAP = 99
        const val OVER_CAP = 100
        const val MANY = 120
        const val WIDTH = 360
        const val HEIGHT = 250
        const val NOTICES = 426
        const val ORIGIN = 0
        const val LARGE = 1.5f
        const val STANDARD = 1f
        const val FRAME = 16L
        val sender = Contact(ContactId("mira"), "Mira")
        val files = Contact(ContactId("files"), "Files")
        val reminder = Contact(ContactId("reminder"), "Reminder")
    }
}
