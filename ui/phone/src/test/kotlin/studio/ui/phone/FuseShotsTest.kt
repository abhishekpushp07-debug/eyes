package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DeadlineState
import studio.engine.director.DirectorState
import studio.engine.director.SpanState
import studio.engine.director.TimePolicy
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.OptionChip
import studio.ui.phone.clock.FuseLine
import studio.ui.phone.clock.LetItPass
import studio.ui.phone.clock.LocalStretch
import studio.ui.phone.clock.burning
import studio.ui.phone.clock.passable
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.statusBar
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** Two answers under a clock, and the clock of the phone above them. */
@Suppress("MagicNumber") // The lengths of a clock and the parts of it.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FuseShotsTest {
    @Test
    fun full() = shot("fuse-full", 20_000)

    @Test
    fun half() = shot("fuse-half", 10_000)

    @Test
    fun lastFifth() {
        shot("fuse-last", 4_000)
        shot("fuse-last", 4_000, ShotConfig.PhoneTall)
    }

    @Test
    fun untimed() = shot("fuse-untimed", 20_000, policy = TimePolicy.Untimed)

    @Test
    fun largeWordsOnASmallPhone() =
        shot("fuse-large", 4_000, ShotConfig.PhoneSmall.copy(dark = true, fontScale = ShotConfig.ACCESSIBLE_FONT))

    @Test
    fun minuteRing() {
        val at = StoryInstant(1_265)
        // Two thirds of the third of five minutes.
        val stretch = SpanState(120_000, 56_000, at + 5, at)
        shot("minute-ring", 20_000, stretch = stretch)
        shot("minute-ring", 20_000, ShotConfig.PhoneTall, stretch = stretch)
    }

    private fun shot(
        name: String,
        leftMs: Long,
        config: ShotConfig = ShotConfig.PhoneTall.copy(dark = true),
        policy: TimePolicy = TimePolicy.Standard,
        stretch: SpanState? = null,
    ) {
        val state = DirectorState(timePolicy = policy, deadline = DeadlineState(1, 20_000, leftMs, null))
        Shot.capture(name, config) {
            StudioTheme(dark = config.dark) {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), LocalStretch provides stretch) {
                    question(state)
                }
            }
        }
    }

    @Composable
    private fun question(state: DirectorState) {
        val space = Studio.dimens
        val now = StoryInstant(1_267)
        Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            statusBar(
                mutableStateOf(now),
                StatusProfile("Mira", 72, now),
                Studio.type.meta.copy(color = Studio.colors.onSurfaceHigh),
                Modifier,
            ) {}
            Column(Modifier.padding(space.space16), Arrangement.spacedBy(space.space8)) {
                FuseLine(state.burning)
                OptionChip("I am at the gate.", {})
                OptionChip("Do not open the door.", {})
                LetItPass(state.passable, {})
            }
        }
    }
}
