package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.engine.bench.Bench.Mix
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundTable
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MarkTest {
    private val bench = BenchFixture.bench
    private val audio = QuietAudio(0L)
    private val desk = BenchDesk(bench).also { it.open { _, _ -> audio } }

    @Test
    fun thePinStandsOnAColumnAndGoesInTenths() {
        desk.reel.follow(15_013L)
        audio.play()
        desk.pin()
        assertEquals(listOf<Any?>(15_000L, 15_000L, 15_000L), listOf(desk.mark.pinMs, desk.reel.placeMs, audio.placeMs))
        assertEquals(BenchRun.RESTS, audio.now, "a strip that ran stops on the pin")
        desk.nudge(1)
        assertEquals(15_100L, desk.reel.placeMs)
        repeat(3) { desk.nudge(-1) }
        assertEquals(listOf<Any?>(14_800L, 14_800L), listOf(desk.mark.pinMs, audio.placeMs))
        assertTrue(desk.mark.answersAt(desk.reel.placeMs))
        assertFalse(desk.mark.answersAt(14_820L), "where the pin is not, the key sets it anew")
        assertFalse(Mark().answersAt(0L))
    }

    @Test
    fun noPinLeavesTheRecording() {
        assertEquals(Mark(), Mark().nudged(1, 1_000L))
        assertEquals(0L, Mark().set(50L, 1_000L).nudged(-1, 1_000L).pinMs)
        val last = checkNotNull(Mark().set(1_000L, 1_000L).nudged(1, 1_000L).pinMs)
        assertEquals(49, SoundBench.frameAt(last), "fifty columns, and the last of them")
        assertEquals(0L..1_020L, Mark().set(20L, 9_000L).span(9_000L))
        assertEquals(7_980L..9_000L, Mark().set(9_000L, 9_000L).span(9_000L))
        assertNull(Mark().span(9_000L))
    }

    @Test
    fun aWrongMarkLeavesEverythingAsItStood() {
        desk.set(Hands(voice = 30f, room = 80f))
        desk.reel.follow(4_000L)
        desk.pin()
        val before = listOf(desk.hands, desk.reel.placeMs, desk.mark.pinMs, audio.placeMs)
        desk.missed(Bench.moment(bench.note, 4_000L))
        assertEquals(before, listOf(desk.hands, desk.reel.placeMs, desk.mark.pinMs, audio.placeMs))
        assertTrue(desk.mark.hollow && desk.mark.answersAt(4_000L))
        desk.nudge(1)
        assertFalse(desk.mark.hollow, "another place was never wrong")
        desk.missed(Bench.moment(bench.note, 4_100L))
        assertTrue(desk.mark.hollow)
        desk.nudge(-1)
        assertTrue(desk.mark.hollow, "the first one is not forgotten over the second")
    }

    @Test
    fun anHourThatWasWrongLeavesThePinAlone() {
        desk.reel.follow(4_000L)
        desk.pin()
        desk.lay(knownHours.first())
        val clock = checkNotNull(desk.clock)
        desk.missed(clock.answer)
        assertEquals(4_000L, clock.laidAtMs)
        assertEquals(false to clock, desk.mark.hollow to desk.clock)
        desk.lay(knownHours.first())
        assertNull(desk.clock, "the same slip again takes it back")
    }

    @Test
    fun aRoundIsOneSecondOnEachSideAndEndsOnThePin() {
        desk.goRound()
        assertFalse(desk.mark.round, "nothing to go round without a pin")
        desk.reel.follow(15_000L)
        desk.pin()
        desk.goRound()
        assertEquals("round 14000 16000", audio.told.last())
        assertEquals(BenchRun.RUNS to 14_000L, audio.now to audio.placeMs)
        assertEquals(14_000L, desk.reel.placeMs)
        assertTrue(desk.mark.answersAt(14_500L), "the key means the pin while its second is heard")
        desk.nudge(1)
        assertEquals("round 14100 16100", audio.told.last())
        desk.press()
        assertEquals(listOf<Any>(false, 15_100L, BenchRun.RESTS), listOf(desk.mark.round, desk.reel.placeMs, audio.now))
        assertEquals("round null null", audio.told.last())
    }

    @Test
    fun aFingerInsideTheSecondListensAndOneThatLeavesItLooksElsewhere() {
        desk.reel.follow(15_000L)
        desk.pin()
        desk.goRound()
        desk.reel.hold()
        desk.reel.move(15_900L)
        assertTrue(desk.mark.round)
        desk.reel.move(16_100L)
        assertEquals(false to 15_000L, desk.mark.round to desk.mark.pinMs)
        assertEquals("round null null", audio.told.last())
        assertFalse(desk.mark.answersAt(desk.reel.placeMs))
    }

    /** Between a press and the next picture only the sound itself knows whether it runs. */
    @Test
    fun aHandOnTheStripAsksTheSoundAndTellsItWhenItIsOff() {
        assertFalse(desk.reel.hold())
        audio.play()
        assertTrue(desk.reel.hold())
        desk.reel.move(5_000L)
        assertEquals("under 5000", audio.told.last(), "the ear hears what the finger passes")
        desk.reel.rest()
        assertEquals("off", audio.told.last())
        desk.press()
        assertEquals(BenchRun.RESTS, audio.now)
        desk.press()
        assertEquals(BenchRun.RUNS, audio.now)
    }

    /** A call takes the sound away. Nobody here has pressed anything. */
    @Test
    fun theStripRunsWithTheEarAndARoundThatACallHasStoppedIsOver() =
        fingerScreen({ LaunchedEffect(Unit) { desk.follow(audio) } }) {
            desk.reel.follow(15_000L)
            desk.pin()
            desk.goRound()
            pause(50)
            audio.placeMs = 14_600L
            pause(50)
            assertEquals(BenchRun.RUNS to 14_600L, desk.run to desk.reel.placeMs)
            audio.pause()
            pause(50)
            assertEquals(listOf<Any>(BenchRun.RESTS, false), listOf(desk.run, desk.mark.round))
            assertEquals(listOf(15_000L, 15_000L), listOf(desk.reel.placeMs, audio.placeMs))
        }

    @Test
    fun thePlaceIsWrittenAsOverTheLine() =
        assertEquals(
            listOf("0:00.0", "0:05.1", "1:23.4", "10:05.0"),
            listOf(20L, 5_180L, 83_400L, 605_000L).map(::written),
        )

    @Test
    fun aBrokenSoundStillTakesAPinButGoesNoRounds() {
        audio.run.value = BenchRun.BROKEN
        desk.reel.follow(6_000L)
        desk.pin()
        desk.goRound()
        assertEquals(false to 6_000L, desk.mark.round to desk.reel.placeMs)
    }

    @Test
    fun aPinMovesNoFader() = staysAsHigh({ markBar(it, {}) }) { pin() }

    @Test
    fun aLaidHourMovesNoFader() = staysAsHigh({ clockBar(it) {} }) { lay(knownHours.first()) }

    private fun staysAsHigh(
        bar: @Composable (BenchDesk) -> Unit,
        play: BenchDesk.() -> Unit,
    ) {
        for ((scale, language) in listOf(1f, 1.15f, 1.3f, 1.5f, 2f).flatMap {
            listOf(
                it to "en",
                it to "hi",
                it to "hi-Latn",
            )
        }) {
            val desk = BenchDesk(bench, 15_000L)
            var high = 0
            fingerScreen({
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.width(328.dp).onSizeChanged { high = it.height }) {
                        benchWords(language) { bar(desk) }
                    }
                }
            }) {
                val before = high
                desk.play()
                pause(100)
                assertEquals(before, high, "$language, letters at $scale")
            }
        }
    }

    /** Eye and words lead to the same second as the ear: the line of the hum breaks there, and it says so. */
    @Test
    fun withoutASoundTheCutIsFoundByItsWords() {
        val words = "The hum breaks off and starts again"

        fun saying(mix: Mix) =
            (0L until bench.lengthMs step 20L).filter { at ->
                bench.page(at, mix).plain.any { it.text == words }
            }
        assertEquals(emptyList(), saying(Mix()), "somebody speaks over it")
        val seen = saying(Mix(voice = 40))
        desk.reel.follow(seen.first())
        desk.pin()
        assertTrue(abs(checkNotNull(desk.mark.pinMs) - BenchFixture.CUT) <= 500L)
        assertTrue(seen.last() - seen.first() <= 500L, "the words are not longer than the answer allows")
    }

    @Test
    fun aRecordingIsFoundAgainAsItWasLeft() {
        val memory = BenchMemory()
        assertNull(memory.desk(bench.note), "nobody has sent it yet")
        memory.shown(SoundTable(listOf(bench), knownHours))
        val first = checkNotNull(memory.desk(bench.note))
        val quiet = QuietAudio(0L)
        first.open { _, _ -> quiet }
        first.set(Hands().toggled(LayerKind.VOICE))
        first.reel.follow(15_000L)
        first.pin()
        first.goRound()
        first.close()
        assertEquals("closed", quiet.told.last())
        val again = memory.desk(bench.note)
        assertSame(first, again)
        assertEquals(knownHours, memory.shown(null).hours, "a locked phone takes nothing away")
        assertEquals(
            listOf<Any?>(0f, 15_000L, 15_000L, false),
            with(first) {
                listOf(hands.voice, reel.placeMs, mark.pinMs, mark.round)
            },
        )
        var from = 0L
        first.open { _, at -> audio.also { from = at } }
        assertEquals(15_000L to "voice 0", from to audio.told.last(), "the sound comes back as it was, too")
    }
}
