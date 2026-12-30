package studio.media.video

import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.rules.FilmVoice
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.TakesInStep
import studio.media.video.host.rules.VideoHost
import studio.media.video.time.InStep
import studio.media.video.time.Order
import studio.script.model.story.FrameClock
import java.util.Random
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TEN_MINUTES = 600_000L

@Suppress("MagicNumber") // Frames, rates and milliseconds of made-up takes.
internal class TakesInStepTest {
    private var now = 0L

    private class Quiet : FilmVoice {
        override fun take(
            pause: () -> Unit,
            volume: (Float) -> Unit,
        ) = true

        override fun give() = Unit
    }

    private fun take(
        name: String,
        fps: Int = 24,
        seconds: Int = 700,
    ) = ClipRef(AssetId(name), hasSmall = true, hasLarge = true, frameCount = fps * seconds, fps = fps)

    /** The worst gap after the first second, or after the fifth where a seek takes its time, and what it cost. */
    private data class Run(
        val frames: Int,
        val seeks: Int,
        val speeds: Int,
    )

    private class Films(
        val first: Int,
        val second: Int = first,
        val offset: Long = 0,
        val half: Boolean = false,
    )

    private fun run(
        first: Fault,
        second: Fault,
        films: Films,
        permits: Int = 2,
    ): Run {
        now = 0
        val decks = DriftDecks({ now }, first, second)
        val engine = StudioVideo(permits, VideoHost(decks, Quiet(), { now }) {})
        val takes = TakesInStep(engine, take("yard", films.first), take("street", films.second), films.offset)
        val clock = checkNotNull(FrameClock.of(films.second * 700, films.second))
        if (films.half) takes.speed(0.5f)
        decks.poll()
        takes.play()
        var worst = 0
        while (now < TEN_MINUTES) {
            now += 16
            decks.poll()
            takes.keep(now)
            if (now < if (second.seek == 0L) 1_000 else 5_000) continue
            val other = decks.decks.getOrNull(1)?.let { clock.frameAt(it.seen) } ?: takes.second.frame()
            worst = maxOf(worst, abs(other - clock.frameAt(decks.decks[0].seen + films.offset)))
        }
        assertEquals(PlaybackState.Playing, takes.second.state.value)
        assertEquals(permits, decks.decks.size)
        return Run(worst, decks.decks.last().seeks, decks.decks.last().speeds)
    }

    @Test
    fun aClockThatIsOffIsHeldWithinOneFrameForTenMinutes() {
        for (fps in listOf(24, 25, 30, 60)) {
            for (pace in listOf(1.015, 0.985, 1.005, 0.995)) {
                val run = run(Fault(), Fault(pace), Films(fps))
                assertTrue(run.frames <= 1 && run.seeks == 0 && run.speeds < 250, "$fps fps, $pace: $run")
            }
        }
    }

    /** A pause of 120 ms is three frames of 24 or 25 in a second and four of 30, and nobody can undo it. */
    @Test
    fun aDecoderThatStallsIsNoFurtherOffThanItsStall() {
        for (fps in listOf(24, 25, 30)) {
            for (every in listOf(7_000L, 20_000L)) {
                val run = run(Fault(), Fault(1.005, every, 120, seek = 250), Films(fps))
                assertTrue(run.frames <= if (fps == 30) 4 else 3, "$fps fps, every $every: $run")
                assertTrue(run.seeks <= 3, "$fps fps, every $every: $run")
            }
        }
    }

    @Test
    fun aStallOfTheFirstFilmIsCaughtUpWithToo() {
        for (fps in listOf(24, 25, 30)) {
            val run = run(Fault(stallEvery = 20_000, stall = 120), Fault(1.005, seek = 250), Films(fps))
            assertTrue(run.frames <= 4 && run.seeks <= 5, "$fps fps: $run")
        }
    }

    @Test
    fun filmsOfOtherRatesAndOtherBeginningsStayTogether() {
        assertTrue(run(Fault(), Fault(1.005), Films(24, 30, 5_020)).frames <= 1)
        assertTrue(run(Fault(), Fault(0.99), Films(30, 25, 12_345)).frames <= 1)
        assertTrue(run(Fault(), Fault(1.015), Films(24, half = true)).frames <= 1)
    }

    @Test
    fun withOneDecoderTheSecondGoesAlongAsStills() {
        assertEquals(0, run(Fault(1.01, 9_000, 200), Fault(), Films(24, 30, 777), permits = 1).frames)
    }

    @Test
    fun wheneverTheyStandTheyStandOnTheSameMoment() {
        for (seed in 1L..300) {
            val dice = Random(seed)
            now = 0
            val decks = DriftDecks({ now }, Fault(1.01, seek = 90), Fault(0.99, 3_000, 200, seek = 140))
            val engine = StudioVideo(1 + dice.nextInt(2), VideoHost(decks, Quiet(), { now }) {})
            val offset = dice.nextInt(20_000) - 10_000L
            val yard = take("yard", 24, 30)
            val street = take("street", listOf(24, 25, 30)[dice.nextInt(3)], 25)
            val takes = TakesInStep(engine, yard, street, offset)
            repeat(30) { round ->
                when (dice.nextInt(5)) {
                    0 -> takes.pause()
                    1 -> takes.step(dice.nextInt(9) - 4)
                    2 -> repeat(5) { takes.seekTo(dice.nextInt(720)) }
                    3 -> takes.first.pause()
                    else -> takes.play()
                }
                repeat(60) {
                    now += 16
                    decks.poll()
                    takes.keep(now)
                }
                if (takes.first.state.value == PlaybackState.Playing) return@repeat
                val moment = checkNotNull(yard.clock).millisAt(takes.first.frame()) + offset
                val wanted = checkNotNull(street.clock).frameAt(moment)
                assertEquals(wanted, takes.second.frame(), "seed $seed, round $round")
                decks.decks.zip(listOf(takes.first, takes.second)).forEach { (deck, film) ->
                    assertEquals(film.frame(), deck.shown, "seed $seed, round $round")
                }
            }
        }
    }

    @Test
    fun theSecondWaitsForItsBeginningAndStandsAtItsEnd() {
        val engine = FakeVideoEngine({ now }, 2)
        val takes = TakesInStep(engine, take("yard", seconds = 10), take("street", seconds = 5), -2_000)

        fun until(time: Long): PlaybackState {
            while (now < time) {
                now += 10
                takes.keep(now)
            }
            return takes.second.state.value
        }
        takes.play()
        assertEquals(PlaybackState.Ready, until(1_900))
        assertEquals(0, takes.second.frame())
        assertEquals(PlaybackState.Playing, until(2_100))
        until(4_000)
        assertEquals(48, takes.second.frame())
        until(7_100)
        assertEquals(119, takes.second.frame())
        assertEquals(PlaybackState.Playing, takes.first.state.value)
        takes.seekTo(72)
        assertEquals(24, takes.second.frame())
        assertEquals(PlaybackState.Playing, takes.second.state.value)
        until(now + 9_000)
        assertEquals(PlaybackState.Ended, takes.first.state.value)
        assertEquals(119, takes.second.frame())
        takes.close()
        assertEquals(null, engine.at(ClipRole.SECOND))
    }

    private class Pair(
        val takes: TakesInStep,
        val second: DriftDeck,
        val until: (Long) -> Unit,
    )

    private fun pair(
        fault: Fault,
        seconds: Int = 700,
    ): Pair {
        now = 0
        val decks = DriftDecks({ now }, Fault(), fault)
        val engine = StudioVideo(2, VideoHost(decks, Quiet(), { now }) {})
        val takes = TakesInStep(engine, take("yard"), take("street", seconds = seconds), 0)
        decks.poll()
        takes.play()
        return Pair(takes, decks.decks[1]) { time ->
            while (now < time) {
                now += 16
                decks.poll()
                takes.keep(now)
            }
        }
    }

    @Test
    fun behindItsEndTheSecondStandsAndIsSentThereOnce() {
        with(pair(Fault(), seconds = 5)) {
            until(1_000)
            takes.seekTo(24 * 60)
            assertEquals(PlaybackState.Paused(119), takes.second.state.value)
            until(4_000)
            assertEquals(PlaybackState.Paused(119), takes.second.state.value)
            assertEquals(1, second.seeks)
            assertEquals(PlaybackState.Playing, takes.first.state.value)
        }
    }

    @Test
    fun everySeekOfARunningPairTakesTheSecondAlongAtOnce() {
        with(pair(Fault())) {
            until(3_000)
            for (frame in listOf(2_400, 480)) {
                takes.seekTo(frame)
                assertEquals(frame, takes.second.frame())
                until(now + 300)
                assertEquals(takes.first.frame(), takes.second.frame())
            }
        }
    }

    @Test
    fun aPairThatStoodBeginsAtNormalSpeed() {
        with(pair(Fault(0.985))) {
            until(20_000)
            assertTrue(second.speed > 1f)
            takes.pause()
            takes.play()
            assertEquals(1f, second.speed)
        }
    }

    @Test
    fun itLooksNoMoreThanTwiceASecondHoweverFarTheyAreApart() {
        val rule = InStep(checkNotNull(FrameClock.of(2_400, 24)))
        assertEquals(Order.Leave, rule.look(0, 0))
        for (gap in listOf(30L, 60_000L)) assertEquals(Order.Leave, rule.look(499, gap))
        assertTrue(rule.look(500, 60_000) is Order.Jump)
    }

    @Test
    fun noMoreThanOneJumpInTwoSecondsAndNoSpeedThatCouldBeSeen() {
        for (seed in 1L..200) {
            val dice = Random(seed)
            val rule = InStep(checkNotNull(FrameClock.of(2_400, 24)))
            var jumped = -2_000L
            for (at in 0L..60_000 step 16) {
                when (val order = rule.look(at, dice.nextInt(2_000) - 1_000L)) {
                    is Order.Jump -> {
                        assertTrue(at - jumped >= 2_000 && order.leadMs in 0..1_000)
                        jumped = at
                    }

                    is Order.Speed -> {
                        assertTrue(order.times in 0.98f..1.02f)
                    }

                    Order.Leave -> {
                        continue
                    }
                }
            }
        }
    }
}
