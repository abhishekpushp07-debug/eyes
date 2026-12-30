package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.DarkSpan
import studio.script.model.story.WallClock
import studio.surfaces.WallSample.MINUTE
import studio.surfaces.WallSample.SECOND
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.LocalFilmPictures
import studio.surfaces.wall.WallAnswers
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
    fun aHoleByDayAndASetClockWithLargeLetters() {
        val (yard, _, _, gate) = WallSample.wrong().wall.feeds
        val day = SMALL.copy(dark = false)
        val marked: WallState.() -> Unit = {
            go(862 * SECOND)
            set(gate, 4 * MINUTE)
            mark(lanes.holes.single())
        }
        shot("hole", 4, config = day, clock = WallSample.wrong(), prepare = marked)
        shot("hole-largest", 4, letters = LARGEST, clock = WallSample.wrong(), prepare = marked)
        shot("slide-largest", 4, letters = LARGEST, clock = WallSample.wrong()) {
            slide.step(yard, 4 * MINUTE)
            slide.lift(yard)
        }
    }

    @Test
    fun byDayAndWithLargeLetters() {
        shot("wall-light", 4, config = SMALL.copy(dark = false)) { go(404 * SECOND) }
        shot("wall-letters", 4, config = SMALL.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) { go(404 * SECOND) }
    }

    /** Letters of 2.0 are larger than a shot can ask for, so they are set on the page itself. */
    @Test
    fun atTheLargestLettersTheTimesMoveUnderAllNames() {
        shot("wall-largest", 6, letters = LARGEST) { go(404 * SECOND) }
        shot("wall-largest-trail", 6, letters = LARGEST) {
            go(408 * SECOND)
            walk.leave(front.exits.single())
            walk.choose(walk.behind.first())
            pause()
            walk.arrive()
        }
    }

    /** One name too long for its row moves the times of all, so that none stands out. */
    @Test
    fun aLongNameMovesEveryTime() {
        val usual = WallSample.clock(4).wall
        val feeds = usual.feeds.map { if (it.id == "stairs") it.copy(label = "Back stairs of the old wing") else it }
        shot("wall-names", 4, letters = 1.5f, clock = WallClock(usual.copy(feeds = feeds), WallSample.films)) {
            go(404 * SECOND)
        }
    }

    @Test
    fun inHindi() {
        shot("wall-hi", 4, language = "hi") { go(404 * SECOND) }
        shot("wall-hi-largest", 4, language = "hi", letters = LARGEST) { go(404 * SECOND) }
    }

    @Suppress("LongParameterList") // Each one is a way in which two pictures differ.
    private fun shot(
        name: String,
        cameras: Int,
        dark: List<DarkSpan> = emptyList(),
        config: ShotConfig = SMALL,
        language: String = "en",
        letters: Float? = null,
        clock: WallClock = WallSample.clock(cameras, dark),
        prepare: WallState.() -> Unit,
    ) {
        Shot.capture(name, config) {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalStudioLexicon provides Words.of(language),
                LocalFilmPictures provides FilmPictures(WallSample.stills::get),
                LocalDensity provides Density(density.density, letters ?: density.fontScale),
            ) {
                StudioTheme(dark = config.dark, reduceMotion = true) {
                    val state = remember { WallState(clock).apply(prepare) }
                    WallPage(QUESTION.getValue(language), state, rememberWallLook(), answers = WallAnswers({}, {}))
                }
            }
        }
    }

    private companion object {
        val SMALL = ShotConfig.PhoneSmall.copy(dark = true)
        const val LARGEST = 2f
        val QUESTION = mapOf("en" to WallHands.QUESTION, "hi" to "वह आँगन से कहाँ गया?")
    }
}
