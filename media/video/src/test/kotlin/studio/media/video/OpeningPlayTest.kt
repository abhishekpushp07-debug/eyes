package studio.media.video

import kotlinx.coroutines.flow.MutableStateFlow
import studio.kernel.AssetId
import studio.kernel.Rng
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.opening.OpeningPlay
import studio.media.video.opening.OpeningState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Milliseconds of a film of six seconds.
internal class OpeningPlayTest {
    private var now = 0L
    private val clip = ClipRef(AssetId("opening"), hasSmall = true, hasLarge = true, frameCount = 150, fps = 25)

    @Test
    fun theFilmEndsInThePhone() {
        val opening = opening()
        assertEquals(OpeningState.Film, opening.state())
        now = 5_999
        assertEquals(OpeningState.Film, opening.state())
        now = 6_000
        assertEquals(OpeningState.Leaving(0f), opening.state())
        now = 6_150
        assertEquals(OpeningState.Leaving(0.5f), opening.state())
        now = 6_300
        assertEquals(OpeningState.Phone, opening.state())
    }

    @Test
    fun skipWorksBeforeAnythingElseDoes() {
        val opening = opening(FakeVideoEngine({ now }, decoders = 0, instant = false))
        opening.skip()
        assertEquals(OpeningState.Leaving(0f), opening.state())
        now = 200
        opening.skip()
        now = 300
        assertEquals(OpeningState.Phone, opening.state())
        assertEquals(OpeningState.Phone, opening(calm = true).also { it.skip() }.state())
    }

    @Test
    fun aBrokenFilmAndOneThatNeverEndsLeadToThePhoneToo() {
        val engine = FakeVideoEngine({ now })
        val broken = opening(engine)
        now = 1_000
        checkNotNull(engine.at(ClipRole.MAIN)).fail("gone")
        assertIs<OpeningState.Leaving>(broken.state())
        now = 1_300
        assertEquals(OpeningState.Phone, broken.state())
        val stuck = OpeningPlay(Stuck(FakeVideoEngine({ now }).open(clip)), 6_000) { now }
        now = 9_300
        assertEquals(OpeningState.Film, stuck.state())
        now = 9_301
        assertIs<OpeningState.Leaving>(stuck.state())
    }

    @Test
    fun aShortCallPausesAndALongOneEndsTheFilm() {
        val engine = FakeVideoEngine({ now })
        val opening = opening(engine)
        now = 2_000
        opening.away()
        opening.away()
        now = 602_000
        assertEquals(OpeningState.Film, opening.state())
        opening.back()
        assertEquals(PlaybackState.Playing, engine.at(ClipRole.MAIN)?.state?.value)
        now += 3_999
        assertEquals(OpeningState.Film, opening.state())
        now += 1
        assertIs<OpeningState.Leaving>(opening.state())
        val long = opening()
        long.away()
        now += 600_001
        long.back()
        assertEquals(OpeningState.Phone, long.state())
    }

    @Test
    fun whateverHappensThePhoneComesAndStays() {
        repeat(20_000) { seed ->
            var rng = Rng(seed.toLong())

            fun draw(bound: Int): Int = rng.nextInt(bound).let { (value, next) -> value.also { rng = next } }
            now = 0
            val engine = FakeVideoEngine({ now }, decoders = draw(2), instant = (draw(2) == 0))
            val opening = opening(engine, calm = (draw(2) == 0))
            var phone = false
            repeat(12) {
                now += draw(900)
                when (draw(9)) {
                    0 -> opening.skip()
                    1 -> opening.away()
                    2 -> opening.back()
                    3 -> engine.permit(draw(2))
                    4 -> engine.at(ClipRole.MAIN)?.fail("gone")
                }
                val state = opening.state()
                if (phone) assertEquals(OpeningState.Phone, state)
                phone = state == OpeningState.Phone
            }
            opening.back()
            now += 8_301
            opening.state()
            now += 300
            assertEquals(OpeningState.Phone, opening.state(), "seed $seed")
            assertTrue(engine.at(ClipRole.MAIN) == null)
        }
    }

    private fun opening(
        engine: FakeVideoEngine = FakeVideoEngine({ now }),
        calm: Boolean = false,
    ) = OpeningPlay(engine.open(clip), 6_000, calm) { now }

    /** A player that says it plays and never comes to an end. */
    private class Stuck(
        real: ClipPlayback,
    ) : ClipPlayback by real {
        override val state = MutableStateFlow<PlaybackState>(PlaybackState.Playing)
    }
}
