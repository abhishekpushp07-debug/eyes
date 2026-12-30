package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench.Clarity
import studio.engine.bench.clarity
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import studio.surfaces.description
import studio.surfaces.spokenScreen
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TurnTest {
    /** Forty invented recordings with two sides in front and behind, every tenth of the turn, and any faders. */
    @Test
    fun withATurnedHeadPictureAndRuleStillSayTheSame() {
        val chance = Random(62)
        var hidden = 0
        var open = 0
        repeat(40) {
            val bench = invented(chance)
            for (turn in -100..100 step 10) {
                val hands = Hands(chance.tens(), chance.tens(), chance.tens(), turn)
                for ((said, drawn) in bench.slices().flatMap { bench.compared(it, hands) }) {
                    assertEquals(said, drawn, "$hands, sound by sound, the rule first")
                    if (said) hidden++ else open++
                }
            }
        }
        assertTrue(hidden > 2_000 && open > 2_000, "$hidden $open")
    }

    @Test
    fun theSlicesFillTheRecordingAndEachVoiceFadesWithItsSide() {
        val bench = BenchFixture.bench
        val slices = bench.slices()
        assertEquals(0L to bench.lengthMs, slices.first().fromMs to slices.last().toMs)
        assertTrue(slices.zipWithNext().all { (one, next) -> one.toMs == next.fromMs })
        val left = Hands(turn = -100)
        for (mark in bench.marks.filter { bench.layer(it)?.kind == LayerKind.VOICE }) {
            val slice = slices.first { mark.fromMs in it.fromMs until it.toMs }
            val near = SoundSide.LEFT in slice.sides(LayerKind.VOICE)
            assertEquals(if (near) 1f else 0f, left.ink(LayerKind.VOICE, slice), mark.id)
        }
        assertEquals(
            1f,
            Hands(turn = -100).share(listOf(SoundSide.LEFT, SoundSide.RIGHT)),
            "where both speak one is near",
        )
    }

    /** Nobody's thumb finds the middle to the pixel, and a head that is nearly ahead would take a little from one side for ever. */
    @Test
    fun aheadAndAllTheWayRoundAreEasyToFind() {
        val stops =
            mapOf(
                -9.9f to 0,
                9.9f to 0,
                10f to 10,
                -10f to -10,
                90f to 90,
                90.5f to 100,
                -90.5f to -100,
                140f to 100,
            )
        stops.forEach { (to, turn) -> assertEquals(turn, Hands().turned(to).turn, "$to") }
    }

    @Test
    fun turnedLessThanHalfNoAnswerIsOffered() {
        val from =
            mapOf(
                -100 to "left",
                -50 to "left",
                -49 to null,
                0 to null,
                49 to null,
                50 to "right",
                100 to "right",
            )
        for ((turn, side) in from) {
            val got =
                listOf(40f, 288f).flatMap { x ->
                    val desk = BenchDesk(BenchFixture.bench).also { it.set(Hands(turn = turn)) }
                    var answers = emptyList<Target.Hotspot>()
                    turning(desk) {
                        pause(MEANT)
                        tap(x)
                        answers = this.answers.toList()
                    }
                    answers
                }
            assertEquals(listOfNotNull(side), got.map { it.region }, "turned by $turn")
        }
    }

    /** The finger, the ear and the key: all of them on the same side, and the app is written from the right. */
    @Test
    fun leftStaysLeftInALanguageWrittenFromTheRight() =
        turning {
            down(200f, 40f)
            to(180f, 40f)
            assertEquals(0, desk.hands.turn, "touching is not turning")
            to(16f, 40f)
            up(16f, 40f)
            assertEquals(-100, desk.hands.turn)
            assertEquals(-100, audio.mix.turn)
            pause(MEANT)
            tap(288f)
            pause(MEANT)
            assertEquals(listOf(100, 0), listOf(desk.hands.turn, answers.size), "on the other side no key stands")
            tap(40f)
            pause(MEANT)
            tap(40f)
            assertEquals(listOf("left"), answers.map { it.region })
            pause(MEANT)
            tap(164f)
            pause(MEANT)
            assertEquals(0, desk.hands.turn, "on the head it looks ahead again")
        }

    @Test
    fun aDoubleTapTurnsTheHeadAndDoesNotAnswer() =
        turning {
            tap(40f)
            pause(300)
            tap(40f)
            assertEquals(listOf(-100, 0), listOf(desk.hands.turn, answers.size))
        }

    @Test
    fun theReaderTurnsTheHeadInSteps() {
        val desk = BenchDesk(BenchFixture.bench)
        spokenScreen({ benchWords { turnBar({ desk.hands }, desk::set) } }) {
            val said =
                listOf(-100f, -60f, -20f, 40f, 90f).map { to ->
                    val head = nodes().single { it.description == "Turn your head" }
                    check(head.config[SemanticsActions.SetProgress].action?.invoke(to) == true)
                    val now = nodes().single { it.description == "Turn your head" }.config
                    assertEquals(3, now[SemanticsProperties.ProgressBarRangeInfo].steps)
                    desk.hands.turn to now[SemanticsProperties.StateDescription]
                }
            val asked =
                listOf(
                    -100 to "left",
                    -50 to "Halfway left",
                    0 to "Straight ahead",
                    50 to "Halfway right",
                    100 to "right",
                )
            assertEquals(asked, said)
        }
    }

    @Test
    fun theKeyMovesNoFader() {
        for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
            for (language in listOf("en", "hi", "hi-Latn")) {
                val desk = BenchDesk(BenchFixture.bench)
                var high = 0
                fingerScreen({
                    CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                        Box(Modifier.width(328.dp).onSizeChanged { high = it.height }) {
                            benchWords(language) { askedSide(desk) {} }
                        }
                    }
                }) {
                    val before = high
                    for (turn in listOf(-100, 100)) {
                        desk.set(Hands(turn = turn))
                        pause(100)
                        assertEquals(before, high, "$language, letters at $scale, turned by $turn")
                    }
                }
            }
        }
    }

    /** One loudspeaker or two: what is turned away grows quiet, and it does not only change its place. */
    @Test
    fun onlyAVoiceWithTwoChannelsHasSides() {
        val bench = BenchFixture.bench
        val one = bench.layers.map { if (it.kind == LayerKind.VOICE) SoundLayer(it.kind, 0, 0, it.picture) else it }
        assertTrue(bench.turns)
        assertFalse(SoundBench(bench.note, bench.file, bench.lengthMs, one, emptyList()).turns)
    }

    private class Turned(
        val desk: BenchDesk,
        val audio: QuietAudio,
        val answers: List<Target.Hotspot>,
        private val screen: FingerScreen,
    ) {
        fun down(
            x: Float,
            y: Float,
        ) = screen.down(x, y)

        fun to(
            x: Float,
            y: Float,
        ) = screen.to(x, y)

        fun up(
            x: Float,
            y: Float,
        ) = screen.up(x, y)

        fun pause(ms: Long) = screen.pause(ms)

        fun tap(x: Float) {
            down(x, 40f)
            up(x, 40f)
        }
    }

    private fun turning(
        desk: BenchDesk = BenchDesk(BenchFixture.bench),
        play: Turned.() -> Unit,
    ) {
        val audio = QuietAudio(0L)
        val answers = mutableListOf<Target.Hotspot>()
        desk.open { _, _ -> audio }
        fingerScreen({
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(Modifier.width(328.dp)) { askedSide(desk) { answers += it as Target.Hotspot } }
            }
        }) { Turned(desk, audio, answers, this).play() }
    }

    /** For every sound of a slice that is not silent: does the rule cover it, and does the picture? */
    private fun SoundBench.compared(
        slice: Slice,
        hands: Hands,
    ): List<Pair<Boolean, Boolean>> {
        val at = (slice.fromMs + slice.toMs) / 2
        if (fades(at)) return emptyList()
        return marks.filter { at in it.fromMs until it.toMs }.mapNotNull { mark ->
            val kind = checkNotNull(layer(mark)).kind
            val heard = clarity(mark, hands.mix(), at)
            val drawn = hands.fog(kind, slice) > 0.2101f || hands.share(slice.sides(kind)) < 0.5f
            val asked = kind != LayerKind.VOICE && slice.sides(kind).size == 1 && heard != Clarity.SILENT
            if (asked) (heard == Clarity.SMUDGE) to drawn else null
        }
    }

    private fun Random.tens() = nextInt(11) * 10f

    /** In a pause long enough for the ear the picture is free at once, a blink (120 ms) before the rule is. */
    private fun SoundBench.fades(at: Long): Boolean {
        val voices = stretches()
        val since = voices.filter { it.toMs <= at }.minOfOrNull { at - it.toMs } ?: lengthMs
        val until = voices.filter { it.fromMs > at }.minOfOrNull { it.fromMs - at } ?: lengthMs
        return voices.none { at in it.fromMs until it.toMs } && since + until >= 240L && minOf(since, until) <= 120L
    }

    private fun invented(chance: Random): SoundBench {
        val layers =
            listOf(
                SoundLayer(LayerKind.VOICE, 0, 1, AssetId("front")),
                SoundLayer(LayerKind.ROOM, 2, 2, AssetId("room")),
                SoundLayer(LayerKind.BEHIND, 3, 4, AssetId("back")),
            )
        val marks =
            List(24) { at ->
                val from = chance.nextLong(0, 990) * 20
                val to = minOf(from + chance.nextLong(5, 120) * 20, 20_000L)
                SoundMark("m$at", from, to, "a sound", chance.nextInt(5))
            }
        return SoundBench(AssetId("note"), AssetId("layers"), 20_000L, layers, marks).also { check(it.valid()) }
    }
}

private const val MEANT = 500L
