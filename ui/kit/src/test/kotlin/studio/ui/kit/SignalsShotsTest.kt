package studio.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import studio.ui.kit.components.Pill
import studio.ui.kit.components.Toast
import studio.ui.kit.components.badgeLabel
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SignalsShotsTest {
    @Test
    fun countsAndSystemLines() {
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

    private companion object {
        const val ONE = 1
        const val DOZEN = 12
        const val MANY = 120
        const val WIDTH = 360
        const val HEIGHT = 250
        const val NOTICES = 426
        val sender = Contact(ContactId("mira"), "Mira")
        val files = Contact(ContactId("files"), "Files")
        val reminder = Contact(ContactId("reminder"), "Reminder")
    }
}
