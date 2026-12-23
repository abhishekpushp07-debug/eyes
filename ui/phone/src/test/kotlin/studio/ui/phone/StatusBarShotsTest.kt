package studio.ui.phone

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.statusBar
import kotlin.test.Test
import kotlin.test.assertEquals

// Boundary times and charge readings use literal fixture values.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StatusBarShotsTest {
    @Test
    fun handlesHalfHourBoundariesMidnightAndFloor() {
        val profile = StatusProfile("", 61, StoryInstant(1422))
        assertEquals("23:42", profile.episodeStart.clock.format())
        assertEquals(61, profile.chargeAt(profile.episodeStart + 29))
        assertEquals(60, profile.chargeAt(profile.episodeStart + 30))
        assertEquals(5, profile.chargeAt(profile.episodeStart + 9999))
        assertEquals(61, profile.chargeAt(profile.episodeStart + -1))
    }

    @Test
    fun repeatedMinuteDoesNotRecomposeAndNextMinuteDoes() {
        val now = mutableStateOf(StoryInstant(360))
        val profile = StatusProfile("", 100, now.value)
        var count = 0
        val observed =
            object : State<StoryInstant> {
                override val value: StoryInstant
                    get() {
                        count++
                        return now.value
                    }
            }
        withShell({ statusBar(observed, profile, TextStyle.Default, {}) {} }) { view ->
            repeat(30) {
                now.value = StoryInstant(360)
                view.settleShell()
            }
            assertEquals(1, count)
            now.value = StoryInstant(361)
            view.settleShell()
            assertEquals(2, count)
        }
    }
}
