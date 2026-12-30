package studio.surfaces

import android.os.SystemClock
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.story.FeedFilm
import studio.script.model.story.FeedRecord
import studio.script.model.story.WallClock
import studio.surfaces.WallSample.SECOND
import studio.surfaces.wall.WallState
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The yard has a film of 200 frames at 401 s, the stairs one at 409 s. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Seconds and frames of an invented wall.
internal class WallFilmTest {
    private val engine = FakeVideoEngine(SystemClock::uptimeMillis)
    private val opened = mutableListOf<String>()
    private val sought = mutableListOf<Pair<String, Int>>()
    private val video =
        object : VideoEngine by engine {
            override fun open(
                clip: ClipRef,
                role: ClipRole,
            ): ClipPlayback {
                val film = engine.open(clip, role).also { opened += clip.assetId.value }
                return object : ClipPlayback by film {
                    override fun seekTo(frame: Int) = film.seekTo(frame).also { sought += clip.assetId.value to frame }
                }
            }
        }
    private val state = WallState(WallSample.clock(4))
    private val playback get() = engine.at(ClipRole.MAIN)

    @Test
    fun theFilmStandsAndStepsWithTheLine() =
        hands {
            state.go(404 * SECOND)
            show(state, video = video)
            pass(200)
            assertEquals(75, playback?.frame())
            tap("One frame on")
            assertEquals(76, playback?.frame())
            tap("One frame back")
            tap("One frame back")
            assertEquals(74, playback?.frame())
            assertEquals(listOf("yard-film"), opened)
        }

    @Test
    fun itRunsWithTheLineToItsEndAndTheNextOneOpens() =
        hands {
            state.go(404 * SECOND)
            show(state, video = video)
            pass(200)
            tap("Play")
            repeat(20) {
                pass(100)
                val wanted = (state.place - 401 * SECOND) / 40
                assertEquals(PlaybackState.Playing, playback?.state?.value)
                assertTrue(abs((playback?.frame() ?: 0) - wanted) <= 6, "${playback?.frame()} and $wanted")
            }
            tap("Pause")
            pass(400)
            assertEquals((state.place - 401 * SECOND) / 40, playback?.frame()?.toLong(), "it stands with the line")
            tap("Play")
            pass(3_500)
            assertTrue(state.place > 409 * SECOND)
            assertNull(playback, "his film is over")
            state.bring(state.clock.wall.feeds[1])
            pass(100)
            assertEquals(listOf("yard-film", "stairs-film"), opened)
            assertEquals(PlaybackState.Playing, playback?.state?.value)
        }

    @Test
    fun afterAStandstillOfThePhoneTheFilmComesBackToTheLine() =
        hands {
            state.go(402 * SECOND)
            show(state, video = video)
            pass(200)
            tap("Play")
            pass(200)
            SystemClock.sleep(2_000)
            pass(100)
            val wanted = (state.place - 401 * SECOND) / 40
            assertTrue(abs((playback?.frame() ?: 0) - wanted) <= 6, "${playback?.frame()} and $wanted")
        }

    @Test
    fun aFilmThatEndsBeforeTheLineDoesNotBeginAgain() =
        hands {
            state.go(408_500)
            show(state, video = video)
            pass(200)
            tap("Play")
            SystemClock.sleep(200)
            val states = mutableListOf<PlaybackState?>()
            repeat(40) {
                pass(16)
                states += playback?.state?.value
            }
            assertTrue(PlaybackState.Ended in states, "$states")
            assertFalse(PlaybackState.Playing in states.dropWhile { it == PlaybackState.Playing }, "$states")
        }

    @Test
    fun anotherFilmInTheSameCameraNeverShowsTheOneBefore() =
        hands {
            val clock = WallSample.clock(4)
            val both =
                listOf(FeedFilm(AssetId("yard-film"), 401 * SECOND), FeedFilm(AssetId("gate-film"), 409 * SECOND))
            val feeds = clock.wall.feeds.map { if (it.id == "yard") it.copy(record = FeedRecord(both)) else it }
            val wall = WallState(WallClock(clock.wall.copy(feeds = feeds), WallSample.films))
            wall.go(408 * SECOND)
            show(wall, video = video)
            pass(200)
            wall.go(410 * SECOND)
            pass(50)
            assertNull(playback)
            pass(200)
            assertEquals(25, playback?.frame())
            assertFalse("yard-film" to 25 in sought, "the old one is not sent to a place of the new one: $sought")
            assertEquals(listOf("yard-film", "gate-film"), opened)
        }

    @Test
    fun aFingerThatPassesFilmsOpensNone() =
        hands {
            state.go(380 * SECOND)
            show(state, video = video)
            repeat(40) {
                state.drag(1_000.0, 0.0)
                pass(16)
            }
            assertEquals(420 * SECOND, state.place)
            assertEquals(emptyList(), opened)
            state.drag(-15_000.0, 0.0)
            pass(200)
            assertEquals(listOf("yard-film"), opened)
        }
}
