package studio.ui.phone

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.shadeDate
import studio.ui.phone.shell.statusBar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Boundary times and charge readings use literal fixture values.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StatusBarShotsTest {
    @Test
    fun handlesHalfHourBoundariesMidnightAndFloor() {
        val start = StoryInstant(1422)
        val profile = StatusProfile("", 61, start)
        assertEquals("23:42", start.clock.format())
        assertEquals(61, profile.chargeAt(start + 29))
        assertEquals(60, profile.chargeAt(start + 30))
        assertEquals(5, profile.chargeAt(start + 9999))
        assertEquals(61, profile.chargeAt(start + -1))
    }

    @Test
    fun absentStoryTimeIsDifferentFromAnAuthoredMidnight() {
        val minute = mutableStateOf<StoryInstant?>(null)
        val profile = StatusProfile("Carrier", 72, null)
        withShell({ statusBar(minute, profile, TextStyle.Default, {}) {} }) { view ->
            assertEquals("", minute.value.shadeDate())
            val day = StoryInstant(1_440L).date
            assertEquals(day.format(), minute.value.shadeDate(day))
            assertFalse("00:00" in view.shellText())
            assertTrue("72%" in view.shellText())
            minute.value = StoryInstant(0)
            view.settleShell()
            assertEquals(StoryInstant(0).date.format(), minute.value.shadeDate(day))
            assertTrue("00:00" in view.shellText())
        }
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
