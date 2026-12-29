package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.script.model.PhoneProfile
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.phone.HandOverPlay
import studio.ui.phone.phone.HandOverState
import studio.ui.phone.phone.PhoneTurn
import studio.ui.phone.phone.figures
import studio.ui.phone.phone.handOverPicture
import studio.ui.phone.shell.PhoneLook
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals

// Samples are places on the timeline in milliseconds.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HandOverShotsTest {
    private val six = listOf<Long>(120, 560, 1_000, 1_250, 1_750, 2_200)

    @Test
    fun sixFramesOnATallPhone() = strip(ShotConfig.PhoneTall.copy(dark = true), six)

    @Test
    fun sixFramesOnASmallLightPhone() = strip(ShotConfig.PhoneSmall, six)

    @Test
    fun largeTextStaysInItsPlace() {
        val large = ShotConfig.PhoneSmall.copy(dark = true, fontScale = ShotConfig.ACCESSIBLE_FONT)
        strip(large, listOf(1_250, 1_990, 2_200, WHOLE))
    }

    @Test
    fun theOtherPhoneIsInTheHandAtOnceWithReducedMotion() = strip(ShotConfig.PhoneTall.copy(dark = true), listOf(0), 0)

    /** The clock goes back by an hour while it is dark, and stands before the other phone rises. */
    @Test
    fun whatTheFramesSayInFigures() {
        val hours = (six + WHOLE).map { at -> play(ShotConfig.PhoneSmall, at, WHOLE).figures }
        assertEquals(listOf("10:00", "10:00", "10:00", "09:11", "09:00", "09:00", "09:00"), hours)
        assertEquals(
            listOf("Carrier · 64%", "09:00", "4 Oct 2024", "2"),
            figures {
                page(play(ShotConfig.PhoneSmall, 0, 0).state.turn)
            },
        )
    }

    private fun strip(
        config: ShotConfig,
        places: List<Long>,
        total: Long = WHOLE,
    ) {
        for (at in places) {
            val play = play(config, at, total)
            Shot.capture("hand-over-$at", config) {
                StudioTheme(
                    dark = config.dark,
                ) { handOverPicture(play, lockStyle(config.dark).heading.clock) { page(play.state.turn) } }
            }
        }
    }

    private fun play(
        config: ShotConfig,
        at: Long,
        total: Long,
    ): HandOverPlay {
        val phone = arrivalTitle.manifest.withPhone(PhoneProfile(dark = config.dark))
        val title = arrivalTitle.copy(manifest = phone)
        val old = PhoneTurn(0, PhoneLook(Color(0xFF2F6F8F), title), StoryInstant(TEN))
        val other = PhoneTurn(40, PhoneLook(Color(0xFFC96F4A), title), StoryInstant(TEN - HOUR))
        return HandOverPlay(old).apply { state = HandOverState(other, old, total, at) }
    }

    @Composable
    private fun page(turn: PhoneTurn) {
        val style = lockStyle(true)
        val wall =
            LockStyle(style.card, style.heading, 0) {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0xFFE0A070), Color(0xFF7A3B52))),
                    ),
                )
            }
        Column(Modifier.fillMaxSize()) {
            BasicText("Carrier · 64%", Modifier.padding(8.dp), style = Studio.type.meta.copy(color = Color.White))
            Box(Modifier.weight(1f)) { lockSurface(lockSample(turn.hour?.epochMinute ?: 0, listOf(2, 1, 1)), wall) {} }
        }
    }

    private companion object {
        const val WHOLE = 2_400L
        const val HOUR = 60L
        const val TEN = 20_000L * 1_440L + 10 * HOUR
    }
}
