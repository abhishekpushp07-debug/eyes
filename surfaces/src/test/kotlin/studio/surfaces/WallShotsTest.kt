package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.DarkSpan
import studio.surfaces.WallSample.MINUTE
import studio.surfaces.WallSample.SECOND
import studio.surfaces.wall.WallPage
import studio.surfaces.wall.WallState
import studio.surfaces.wall.rememberWallLook
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes of an invented wall.
internal class WallShotsTest {
    private val covered = DarkSpan(8 * MINUTE, 10 * MINUTE + 30 * SECOND, "The lens is covered")

    @Test
    fun twoFourAndSixCameras() {
        for (count in listOf(2, 4, 6)) shot("wall-$count", count) { go(404 * SECOND) }
    }

    @Test
    fun aDarkCameraSaysSoItself() {
        shot("wall-dark", 4, listOf(covered)) {
            bring(clock.wall.feeds[2])
            go(9 * MINUTE)
        }
        shot("wall-dark-words", 4, listOf(covered.copy(text = null))) {
            bring(clock.wall.feeds[2])
            go(9 * MINUTE)
        }
    }

    @Test
    fun aLaneComesToTheFrontWhereTheLineStands() {
        shot("wall-front", 4) {
            go(424 * SECOND)
            bring(clock.wall.feeds[2])
        }
    }

    @Test
    fun byDayAndWithLargeLetters() {
        shot("wall-light", 4, config = SMALL.copy(dark = false)) { go(404 * SECOND) }
        shot("wall-letters", 4, config = SMALL.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) { go(404 * SECOND) }
    }

    private fun shot(
        name: String,
        cameras: Int,
        dark: List<DarkSpan> = emptyList(),
        config: ShotConfig = SMALL,
        prepare: WallState.() -> Unit,
    ) {
        Shot.capture(name, config) {
            StudioTheme(dark = config.dark, reduceMotion = true) {
                val state = remember { WallState(WallSample.clock(cameras, dark)).apply(prepare) }
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    WallPage("Where did he go after the yard?", state, rememberWallLook(WallSample.stills))
                }
            }
        }
    }

    private companion object {
        val SMALL = ShotConfig.PhoneSmall.copy(dark = true)
    }
}
