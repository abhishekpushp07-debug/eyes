package studio.engine.bench

import studio.engine.bench.Bench.Clarity.CLEAR
import studio.engine.bench.Bench.Clarity.SILENT
import studio.engine.bench.Bench.Clarity.SMUDGE
import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class HearingTest {
    // The left voice speaks from 0 to 4 s and from 6 s on, the right one from 5 to 5.7 s. The pause is 4 to 5 s.
    private val left = SoundMark("a", 0, 4_000, "soft words", 0)
    private val right = SoundMark("b", 5_000, 5_700, "short words", 1)
    private val again = SoundMark("c", 6_000, 9_000, "more words", 0)
    private val hum = SoundMark("d", 0, 9_000, "low hum", 2)
    private val under = SoundMark("e", 1_000, 3_000, "two tones", 3)
    private val across = SoundMark("f", 3_000, 6_000, "slow knocks", 3)
    private val whole = SoundMark("g", 0, 9_000, "one evening")
    private val bench = bench(listOf(left, right, again, hum, under, across, whole))

    private fun bench(marks: List<SoundMark>) =
        SoundBench(
            AssetId("note"),
            AssetId("note-layers"),
            9_000,
            listOf(
                SoundLayer(LayerKind.VOICE, 0, 1, AssetId("pic-voice")),
                SoundLayer(LayerKind.ROOM, 2, 2, AssetId("pic-room")),
                SoundLayer(LayerKind.BEHIND, 3, 3, AssetId("pic-behind")),
            ),
            marks,
        )

    private data class Case(
        val mark: SoundMark,
        val atMs: Long,
        val mix: Mix,
        val expected: Clarity,
    )

    private val table =
        listOf(
            // its own fader: a fifth is the last thing heard
            Case(under, 2_000, Mix(voice = 0, behind = 20), CLEAR),
            Case(under, 2_000, Mix(voice = 0, behind = 19), SILENT),
            Case(hum, 2_000, Mix(voice = 0, room = 20), CLEAR),
            Case(hum, 2_000, Mix(voice = 0, room = 19), SILENT),
            Case(left, 2_000, Mix(voice = 20), CLEAR),
            Case(left, 2_000, Mix(voice = 19), SILENT),
            // the voice over it: it hides what is less than twice as high
            Case(under, 2_000, Mix(), SMUDGE),
            Case(under, 2_000, Mix(voice = 51), SMUDGE),
            Case(under, 2_000, Mix(voice = 50), CLEAR),
            Case(under, 2_000, Mix(voice = 31, behind = 60), SMUDGE),
            Case(under, 2_000, Mix(voice = 30, behind = 60), CLEAR),
            Case(hum, 2_000, Mix(voice = 51, behind = 0), SMUDGE),
            // a voice nobody hears hides nothing
            Case(under, 2_000, Mix(voice = 20, behind = 30), SMUDGE),
            Case(under, 2_000, Mix(voice = 19, behind = 30), CLEAR),
            // the pause of the voice, a moment inside its edges
            Case(across, 4_119, Mix(), SMUDGE),
            Case(across, 4_120, Mix(), CLEAR),
            Case(across, 4_879, Mix(), CLEAR),
            Case(across, 4_880, Mix(), SMUDGE),
            // the turned head
            Case(right, 5_300, Mix(turn = -50), CLEAR),
            Case(right, 5_300, Mix(turn = -51), SMUDGE),
            Case(right, 5_300, Mix(turn = -80), SMUDGE),
            Case(right, 5_300, Mix(turn = -81), SILENT),
            Case(right, 5_300, Mix(turn = 100), CLEAR),
            Case(left, 2_000, Mix(turn = 81), SILENT),
            // a turned head uncovers what the far voice hid, and nothing touches the whole recording
            Case(across, 5_300, Mix(turn = -49), SMUDGE),
            Case(across, 5_300, Mix(turn = -50), CLEAR),
            Case(whole, 2_000, Mix(voice = 0, room = 0, behind = 0, turn = 100), CLEAR),
        )

    @Test
    fun everyLimitHoldsOnBothOfItsEdges() {
        for (case in table) assertEquals(case.expected, bench.clarity(case.mark, case.mix, case.atMs), "$case")
    }

    @Test
    fun aPauseOfTheVoiceGivesTheSoundAwayAndACoveredOneWaitsForTheFader() {
        assertEquals(4_120, bench.clearFrom(across, Mix()))
        assertEquals(CLEAR, bench.clarity(across, Mix()))
        assertNull(bench.clearFrom(under, Mix()))
        assertEquals(SMUDGE, bench.clarity(under, Mix()))
        assertEquals(1_000, bench.clearFrom(under, Mix(voice = 50)))
        assertEquals(SILENT, bench.clarity(across, Mix(behind = 0)))
    }

    @Test
    fun aGapBetweenTwoWordsIsNoPause() {
        fun gap(ms: Long) =
            bench(listOf(left, SoundMark("c", 4_000 + ms, 9_000, "more words", 0), across)).clearFrom(across, Mix())
        assertNull(gap(240))
        assertEquals(4_120, gap(260))
    }

    @Test
    fun aSmudgeGivesNoHintOfWhatItIs() {
        val other = bench(bench.marks.map { it.copy(id = "z${it.id}", text = "something else, and longer") })
        for (mix in listOf(Mix(), Mix(voice = 30), Mix(behind = 10), Mix(turn = -60))) {
            for ((mark, twin) in bench.marks.zip(other.marks)) {
                assertEquals(bench.clarity(mark, mix), other.clarity(twin, mix))
            }
        }
    }

    @Test
    fun aFaderOrAHeadPastItsEndStaysAtItsEnd() {
        val mix = Mix().with(LayerKind.VOICE, 140).with(LayerKind.ROOM, -5).with(LayerKind.BEHIND, 40)
        assertEquals(listOf(100, 0, 40), LayerKind.entries.map(mix::level))
        assertEquals(listOf(100, 100, 0), SoundSide.entries.map(mix.copy(turn = -300)::share))
        assertTrue(LayerKind.entries.all { Mix().level(it) == 100 }, "As it opens it is the plain note")
    }
}
