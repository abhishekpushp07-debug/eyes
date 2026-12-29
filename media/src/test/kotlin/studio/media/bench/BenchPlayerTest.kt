package studio.media.bench

import studio.kernel.AssetId
import studio.media.audio.ClipPhase
import studio.media.bench.LayerPcm.Companion.HOP
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class BenchPlayerTest {
    private val slot = FakeSlot()
    private val pcm = pcm(10_000, 1) { frame, _ -> 1_000 + frame / HOP }
    private val made = mutableListOf<FakeTransport>()
    private var broken = false
    private val tape get() = made.last()
    private val sound = BenchSound(AssetId("layers"), 10_000, listOf(BenchSide.MIDDLE))
    private val player =
        BenchPlayer(slot::lease) {
            FakeTransport(pcm, sound.sides.filterNotNull()).also {
                it.broken = broken
                made += it
            }
        }

    private val phase get() = player.state.value.phase

    private fun sounds(ms: Int = 200) = tape.run(ms).any { it != 0 }

    private val span = 2_000L until 4_000L
    private val commands: Map<String, Pair<() -> Unit, (Model) -> Model>> =
        mapOf(
            "play" to (player::play to { it.copy(run = true) }),
            "pause" to (player::pause to { it.copy(run = false) }),
            "seek" to ({ player.seek(3_000) } to { it.copy(place = 3_000, under = null) }),
            "slow" to ({ player.slow(true) } to { it.copy(slow = true) }),
            "full" to ({ player.slow(false) } to { it.copy(slow = false) }),
            "round" to ({ player.round(span) } to { it.copy(round = span) }),
            "straight" to ({ player.round(null) } to { it.copy(round = null) }),
            "drag" to ({ player.drag(2_500) } to { it.copy(under = 2_500) }),
            "drop" to (player::drop to { it.copy(under = null, place = it.under ?: it.place) }),
            "mix" to ({ player.mix(intArrayOf(80), 10) } to { it }),
        )

    @Test
    fun everyPairOfCommandsInBothOrdersMeansWhatEachOfThemSays() {
        for (first in commands.keys) {
            for (second in commands.keys) {
                for (playing in listOf(
                    false,
                    true,
                )) {
                    check(first, second, playing)
                }
            }
        }
        assertTrue(made.size == 200 && made.all { it.closes == 1 })
    }

    private fun check(
        first: String,
        second: String,
        playing: Boolean,
    ) {
        val name = "$first, $second, playing=$playing"
        var model = Model(run = playing, place = 1_000)
        player.open(sound, 1_000)
        if (playing) player.play()
        for (command in listOf(first, second)) {
            val (act, say) = commands.getValue(command)
            act()
            model = say(model)
        }
        assertEquals(
            BenchState(if (model.run) ClipPhase.PLAYING else ClipPhase.PAUSED, model.slow, model.round),
            player.state.value,
            name,
        )
        assertEquals(model.under ?: model.place, player.positionMs, name)
        assertEquals(model.run || model.under != null, sounds(), name)
        assertEquals(model.after200Ms(), player.positionMs, name)
        player.close()
        assertFalse(sounds(), name)
        assertTrue(slot.free, name)
    }

    @Test
    fun aRoundStaysInItsSpanAndInTheRecording() {
        player.open(sound)
        for ((asked, kept) in listOf(
            3_000L until 5_000L to (3_000L until 5_000L),
            9_500L until 11_500L to (9_500L until 10_000L),
            -900L until 1_100L to (0L until 1_100L),
            5_000L until 5_010L to (5_000L until 5_200L),
            9_990L until 9_995L to (9_800L until 10_000L),
        )) {
            player.round(asked)
            assertEquals(kept, player.state.value.round)
            player.play()
            tape.run(FakeTransport.LAG * 20 + 60)
            for (turn in 1..300) {
                tape.run(20)
                assertTrue(player.positionMs in kept, "$asked: ${player.positionMs}")
            }
            player.pause()
        }
    }

    @Test
    fun theFirstSoundTakesTheSlotAndEveryWayOutGivesItBack() {
        val ways =
            mapOf<String, () -> Unit>(
                "closed" to player::close,
                "failed" to { tape.fail() },
                "closed twice" to { repeat(2) { player.close() } },
                "another one opened" to { player.open(sound) },
            )
        for (begin in listOf(player::play, { player.drag(400) })) {
            for ((name, leave) in ways) {
                player.open(sound)
                assertTrue(slot.free, name)
                begin()
                assertTrue(!slot.free && sounds(), name)
                val left = tape
                leave()
                assertTrue(slot.free, name)
                assertEquals(1, left.closes, name)
                assertTrue(left.run(200).all { it == 0 }, name)
            }
        }
    }

    @Test
    fun aFileThatWillNotOpenLeavesThePlaceToTheFinger() {
        broken = true
        player.open(sound, 1_500)
        assertEquals(ClipPhase.ERROR to 1_500L, phase to player.positionMs)
        player.play()
        player.drag(4_000)
        assertEquals(4_000, player.positionMs)
        assertTrue(slot.free, "What cannot sound does not take the slot")
        player.drop()
        assertEquals(4_000, player.positionMs)
        player.seek(99_000)
        player.round(span)
        assertEquals(ClipPhase.ERROR to 10_000L, phase to player.positionMs)
        broken = false
        player.open(sound)
        player.play()
        assertTrue(sounds())
        tape.fail()
        assertEquals(ClipPhase.ERROR to 120L, phase to player.positionMs, "A file that breaks off keeps its place")
        player.open(sound)
        slot.allowed = false
        player.play()
        assertTrue(player.state.value.mute)
        tape.fail()
        assertFalse(player.state.value.mute, "no plug brings back a file that is broken")
    }

    @Test
    fun aCallALockOrAPulledPlugStopsItAndThePlaceStays() {
        player.open(sound)
        player.play()
        assertTrue(sounds())
        slot.allowed = false
        slot.end()
        assertEquals(ClipPhase.PAUSED, phase)
        assertEquals(0f, tape.gain, "At once, not after the buffer")
        assertFalse(player.state.value.mute, "it rests, and so does everybody else")
        player.play()
        assertEquals(ClipPhase.PLAYING, phase)
        assertFalse(sounds(), "During the call the strip moves in silence")
        assertTrue(player.state.value.mute, "and it says so")
        player.pause()
        assertTrue(player.state.value.mute, "for as long as nothing else is known")
        slot.allowed = true
        player.play()
        assertTrue(sounds())
        assertFalse(player.state.value.mute)
    }

    @Test
    fun aCallDuringADragLetsTheStripGoWhereItIs() {
        player.open(sound)
        player.drag(5_000)
        slot.allowed = false
        slot.end()
        assertFalse(tape.tape.order.sounding)
        assertEquals(ClipPhase.PAUSED to 5_000L, phase to player.positionMs)
        player.drop()
        assertFalse(tape.tape.order.sounding, "A lifted finger starts nothing")
        player.drag(5_100)
        assertFalse(sounds(), "It moves on in silence")
        assertTrue(player.state.value.mute)
        player.drop()
        slot.allowed = true
        assertFalse(sounds())
        assertEquals(ClipPhase.PAUSED to 5_100L, phase to player.positionMs)
        player.drag(5_200)
        assertTrue(sounds(), "The next touch asks again")
        assertFalse(player.state.value.mute)
    }

    @Test
    fun aLockWithoutTheSlotStopsItToo() {
        slot.allowed = false
        player.open(sound)
        player.play()
        player.drag(5_000)
        player.rest()
        assertFalse(tape.tape.order.sounding)
        assertEquals(ClipPhase.PAUSED to 5_000L, phase to player.positionMs)
    }

    @Test
    fun withTheSoundOffTheSameSecondComesUnderTheLine() {
        slot.allowed = false
        player.open(sound)
        player.play()
        assertEquals(ClipPhase.PLAYING, phase)
        assertFalse(sounds(1_000))
        assertEquals(1_000L - FakeTransport.LAG * 20, player.positionMs)
    }

    @Test
    fun aShadowIsNotHeardUntilItSpeaksWhereItIs() {
        player.open(sound)
        player.shadow(2_000)
        assertFalse(sounds(1_000))
        assertTrue(slot.free, "Nobody else falls silent for it")
        assertEquals(ClipPhase.PAUSED to 3_000L - FakeTransport.LAG * 20, phase to player.positionMs)
        player.play()
        assertTrue(!slot.free && tape.run(20).all { it != 0 }, "The next piece is heard, with no hole and no edge")
        assertEquals(ClipPhase.PLAYING to 3_020L - FakeTransport.LAG * 20, phase to player.positionMs)
        player.shadow(9_000)
        assertTrue(sounds() && player.positionMs < 4_000, "Who speaks is no shadow")
        for (stop in listOf(player::pause, player::rest)) {
            player.open(sound)
            player.shadow(500)
            stop()
            assertFalse(tape.tape.order.sounding, "It ends with its page like any other sound")
        }
    }

    @Test
    fun theVolumeOfTheTitleReachesTheBench() {
        player.open(sound)
        assertEquals(0f, tape.gain, "Nothing may leave before it was asked for")
        player.play()
        slot.volume(0.25f)
        assertEquals(0.25f, tape.gain)
    }

    @Test
    fun itEndsOnceAndBeginsAgainFromTheFront() {
        player.open(sound, 9_900)
        player.play()
        val old = tape.tape.order
        tape.run(400)
        assertEquals(ClipPhase.ENDED to 10_000L, phase to player.positionMs)
        player.round(null)
        assertEquals(ClipPhase.ENDED, phase)
        player.play()
        tape.end(old)
        assertEquals(ClipPhase.PLAYING to 0L, phase to player.positionMs, "An old end does not stop a new start")
        player.seek(10_000)
        player.pause()
        player.play()
        assertEquals(0, player.positionMs)
        player.seek(9_990)
        tape.run(400)
        player.drag(6_000)
        player.drop()
        assertEquals(ClipPhase.PAUSED to 6_000L, phase to player.positionMs)
    }

    @Test
    fun anotherRecordingBeginsFreshAndTheOldOneIsNotHeardAgain() {
        player.open(sound)
        player.mix(intArrayOf(0), 0)
        player.play()
        val old = tape
        player.open(sound, 2_000)
        old.fail()
        old.end(old.tape.order)
        assertEquals(ClipPhase.PAUSED to 2_000L, phase to player.positionMs)
        assertEquals(1, old.closes)
        player.play()
        assertFalse(sounds(), "The faders stay as they were left")
        player.mix(intArrayOf(100, 100), 0)
        assertFalse(sounds(), "Levels for another file are not taken")
        player.close()
        assertEquals(BenchState(), player.state.value)
        assertTrue(slot.free)
    }
}
