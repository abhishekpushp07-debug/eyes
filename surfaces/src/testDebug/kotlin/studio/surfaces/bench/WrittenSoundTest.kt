package studio.surfaces.bench

import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class WrittenSoundTest {
    private val words = BenchWords.under(Lexicon(emptyMap()))
    private val tone = SoundMark("tone", 1_000L, 2_000L, "A long high tone, far away", 3)
    private val knock = SoundMark("knock", 3_000L, 3_100L, "A knock", 3)
    private val hum = SoundMark("hum", 1_000L, 4_000L, "A hum", 2)
    private val left = SoundMark("left", 0L, 5_000L, "I am late", 0)
    private val right = SoundMark("right", 1_500L, 5_000L, "Again?", 1)
    private val all = SoundMark("all", 0L, 9_000L, "Two people talk")
    private val bench =
        SoundBench(
            AssetId("note"),
            AssetId("layers"),
            9_000L,
            listOf(
                SoundLayer(LayerKind.VOICE, 0, 1, AssetId("front")),
                SoundLayer(LayerKind.ROOM, 2, 2, AssetId("room")),
                SoundLayer(LayerKind.BEHIND, 3, 3, AssetId("back")),
            ),
            listOf(knock, tone, hum, right, left, all),
        ).also { check(it.valid()) }

    @Test
    fun eachOfTheFourReasonsIsEnough() {
        assertFalse(WordReasons().shown)
        val given = listOf(WordReasons(titleSilent = true), WordReasons(phoneSilent = true), WordReasons(reader = true))
        for (reason in given) assertTrue(reason.shown && !reason.free, "$reason leaves no choice, so it offers none")
        assertTrue(WordReasons(asked = true).let { it.shown && it.free })
    }

    @Test
    fun aSmudgeTellsNothingButThatItIsThere() {
        val covered: Ear = { mark, _ -> if (mark.channel in 2..3) Caught.SMUDGE else Caught.SILENT }
        val pages = listOf(1_200L, 2_500L, 3_050L).map { bench.page(it, false, covered) }
        assertEquals(
            setOf(Page(emptyList(), something = true)),
            pages.toSet(),
            "two sounds, one sound, a long or a short one",
        )
        assertEquals("Something behind the voice", pages.map { words.spoken(bench, it) }.toSet().single())
        val none = bench.page(6_000L, false, covered)
        assertEquals("No sound here", words.spoken(bench, none))
    }

    @Test
    fun whenTheVoiceGoesTheWordsOfWhatWasBehindItStandThere() {
        fun page(voice: Float) =
            bench.page(1_600L, false) { mark, _ ->
                when {
                    bench.layer(mark)?.kind == LayerKind.VOICE -> if (voice < 20) Caught.SILENT else Caught.CLEAR
                    mark.channel == null || voice <= 50 -> Caught.CLEAR
                    else -> Caught.SMUDGE
                }
            }
        assertEquals(
            Page(listOf(all, left, right), something = true),
            page(100f),
            "whole recording, then left before right",
        )
        assertEquals(Page(listOf(all, left, right, hum, tone)), page(50f))
        assertEquals(Page(listOf(all, hum, tone)), page(0f))
        assertEquals(
            "Two people talk\nVoice, left: I am late\nVoice, right: Again?\nSomething behind the voice",
            words.spoken(bench, page(100f)),
        )
        assertEquals("Two people talk\nRoom: A hum\nBehind: A long high tone, far away", words.spoken(bench, page(0f)))
    }

    @Test
    fun aRunningStripLeavesShortSoundsTimeToBeReadAndARestingOneIsExact() {
        val clear: Ear = { mark, _ -> if (mark.channel == 3) Caught.CLEAR else Caught.SILENT }
        assertEquals(listOf(knock), bench.page(3_200L, true, clear).plain)
        assertEquals(emptyList(), bench.page(3_200L, false, clear).plain)
        assertEquals(emptyList(), bench.page(3_400L, true, clear).plain, "seven signs are read by then")
        assertEquals(listOf(tone), bench.page(2_200L, true, clear).plain)
        val hidden: Ear = { _, _ -> Caught.SMUDGE }
        assertEquals(Page(something = false), bench.page(9_000L, true, hidden), "a hidden sound leaves nothing behind")
    }

    @Test
    fun aNewSoundTakesThePlaceOfTheOneBefore() {
        val next = SoundMark("next", 3_150L, 5_000L, "Steps", 3)
        val more = SoundBench(bench.note, bench.file, bench.lengthMs, bench.layers, bench.marks + next)
        val clear: Ear = { mark, _ -> if (mark.channel == 3) Caught.CLEAR else Caught.SILENT }
        assertEquals(listOf(next), more.page(3_200L, true, clear).plain)
    }
}
