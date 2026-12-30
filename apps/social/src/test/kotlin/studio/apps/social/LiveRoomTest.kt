package studio.apps.social

import studio.apps.social.live.LiveTime
import studio.engine.director.TimePolicy
import studio.engine.session.Intent
import studio.engine.session.StreamState
import studio.kernel.StoryInstant
import studio.media.video.api.PlaybackState
import studio.script.model.ir.OpContext
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The same two minutes of [LiveStory], from everywhere he can be meanwhile. */
@Suppress("MagicNumber") // Seconds and frames of one film.
internal class LiveRoomTest {
    private val room = LiveStory.room
    private val chat = LiveStory.chat
    private val nine = LiveStory.nine

    @Test
    fun itEndsAtItsMinuteWhicheverAppIsInFront() {
        for (place in listOf(OpContext.InThread(room.id), OpContext.InThread(chat.id), null)) {
            evening {
                time.advance(5_000)
                play(Intent.Focus(place))
                time.advance(114_999)
                assertIs<StreamState.Live>(shown, "Too early in $place")
                time.advance(1)
                assertIs<StreamState.Ended>(shown, "Late in $place")
                assertNull(screen.span)
                play(Intent.Focus(OpContext.InThread(room.id)))
                assertIs<StreamState.Ended>(shown, "He comes back too late from $place")
            }
        }
    }

    /** Only the phone in his hand has minutes. While the game is not there, none of them goes by, and the end is not missed. */
    @Test
    fun awayFromTheGameOverThatMinuteItEndsWhenItsTimeIsUp() =
        evening {
            time.advance(90_000)
            play(Intent.Pause)
            time.advance(600_000)
            assertIs<StreamState.Live>(shown)
            play(Intent.Resume)
            time.advance(29_999)
            assertIs<StreamState.Live>(shown)
            time.advance(1)
            assertIs<StreamState.Ended>(shown)
        }

    @Test
    fun withoutAClockItWaitsForHimAndHisHandLeadsOut() =
        evening(LiveStory.asks) {
            session.setTimePolicy(TimePolicy.Untimed)
            play(Intent.Focus(OpContext.InThread(chat.id)))
            time.advance(600_000)
            assertIs<StreamState.Live>(shown, "It waits for him")
            play(Intent.Focus(OpContext.InThread(room.id)))
            time.advance(600_000)
            assertIs<StreamState.Live>(shown, "So does her question")
            assertEquals(
                0,
                session.state.value.interaction
                    ?.index,
            )
            val taken = mutableListOf<Boolean>()
            session.letPass(session.state.value, taken::add)
            time.advance(60_000)
            assertEquals(listOf(true), taken)
            assertIs<StreamState.Ended>(shown)
        }

    @Test
    fun aCountNobodyWroteIsNeverShown() =
        evening {
            repeat(11) {
                assertNull(assertIs<StreamState.Live>(shown).viewers)
                time.advance(10_000)
            }
        }

    @Test
    fun awayForFortySecondsIsFortySecondsOfFilm() =
        evening {
            val film = enter()
            time.advance(30_000)
            look(film)
            assertEquals(30f, film.seconds())
            film.close()
            play(Intent.Focus(OpContext.InThread(chat.id)))
            time.advance(40_000)
            val again = enter()
            assertEquals(70f, again.seconds())
            assertEquals(PlaybackState.Playing, again.state.value)
            time.advance(49_000)
            assertEquals(119f, again.seconds(), "It goes on by itself")
        }

    /** The film is set right only when it has gone astray, so nobody sees it twitch. */
    @Test
    fun aFilmThatRunsWellIsLeftAlone() =
        evening {
            val film = enter()
            time.advance(30_000)
            film.seekTo(film.frame() + 3)
            look(film)
            assertEquals(30 * LiveStory.FPS + 3, film.frame())
            film.seekTo(5 * LiveStory.FPS)
            look(film)
            assertEquals(30f, film.seconds())
        }

    @Test
    fun onlyLeavingTheGameStopsIt() =
        evening {
            val film = enter()
            time.advance(30_000)
            play(Intent.Pause)
            look(film)
            time.advance(600_000)
            assertEquals(30f, film.seconds())
            play(Intent.Resume)
            look(film)
            time.advance(10_000)
            assertEquals(40f, film.seconds())
        }

    @Test
    fun aLongerClockShowsTheSamePictureToTheSameWords() =
        evening {
            session.setTimePolicy(TimePolicy.Extended)
            time.advance(0)
            val film = enter()
            time.advance(180_000)
            look(film)
            assertTrue(abs(60f - film.seconds()) < 0.1f, "${film.seconds()}")
            assertTrue(
                film.state.value is PlaybackState.Paused,
                "It goes in steps: no film runs at a third of its speed",
            )
        }

    @Test
    fun withoutAClockThePictureStandsWhereTheStoryIs() {
        val span = TimePolicy.Span(120_000, 120_000, nine + 10, nine)
        val place = { told: StoryInstant? -> LiveTime(span, TimePolicy.Untimed, told).placeMs(77, 120_000) }
        assertEquals(listOf(0L, 0L, 60_000L), listOf(place(null), place(nine), place(nine + 5)))
        val mine = LiveTime(span.copy(totalMs = 0, remainingMs = 0), TimePolicy.Standard, nine + 5)
        assertEquals(20_000, mine.placeMs(77, 40_000))
        assertFalse(mine.runs)
        assertEquals(0, LiveTime(null, TimePolicy.Standard, nine).placeMs(77, 40_000))
    }
}
