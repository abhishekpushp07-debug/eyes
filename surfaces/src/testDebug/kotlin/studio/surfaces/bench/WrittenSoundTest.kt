package studio.surfaces.bench

import studio.engine.bench.Bench.Mix
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import studio.script.model.words.P62Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class WrittenSoundTest {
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
    fun eachReasonIsEnough() {
        assertFalse(WordReasons().shown)
        val given =
            listOf(
                WordReasons(titleSilent = true),
                WordReasons(broken = true),
                WordReasons(mute = true),
                WordReasons(phone = PhoneSays(silent = true)),
                WordReasons(phone = PhoneSays(reader = true)),
            )
        for (reason in given) assertTrue(reason.shown && !reason.free, "$reason leaves no choice, so it offers none")
        for (reason in listOf(
            WordReasons(asked = true),
            WordReasons(phone = PhoneSays(captions = true)),
            WordReasons(readsNotes = true),
        )) {
            assertTrue(reason.shown && reason.free, "$reason")
        }
    }

    @Test
    fun whoSendsTheWordsAwayIsRidOfThemUnlessNothingElseIsLeft() {
        assertFalse(WordReasons(phone = PhoneSays(captions = true), readsNotes = true, asked = false).shown)
        for (reason in listOf(
            WordReasons(titleSilent = true),
            WordReasons(broken = true),
            WordReasons(mute = true),
            WordReasons(phone = PhoneSays(silent = true)),
            WordReasons(phone = PhoneSays(reader = true)),
        )) {
            assertTrue(reason.copy(asked = false).shown, "$reason")
        }
    }

    @Test
    fun aSmudgeTellsNothingButThatItIsThere() {
        val covered = listOf(1_600L, 2_500L, 3_050L).map { bench.page(it, false, Mix()) }
        val same = Page(listOf(all, left, right), something = true)
        assertEquals(setOf(same), covered.toSet(), "two sounds, one sound, a long or a short one")
        val muted = Mix(room = 0, behind = 0)
        assertEquals(Page(listOf(all, left, right)), bench.page(1_600L, false, muted), "a muted layer is no secret")
        for (language in languages) {
            val lines = Words.of(language).spoken(bench, same).lines()
            assertEquals(4, lines.size)
            assertEquals(Words.of(language).text(P62Words.SOMETHING), lines.last())
        }
    }

    @Test
    fun whenTheVoiceGoesTheWordsOfWhatWasBehindItStandThere() {
        fun page(voice: Int) = bench.page(1_600L, false, Mix(voice = voice))
        assertEquals(
            Page(listOf(all, left, right), something = true),
            page(51),
            "whole recording, then left before right",
        )
        assertEquals(Page(listOf(all, left, right, hum, tone)), page(50))
        assertEquals(Page(listOf(all, hum, tone)), page(0))
        val words = Words.of("en")
        assertEquals(
            "Two people talk\nVoice, left: I am late\nVoice, right: Again?\nSomething behind the voice",
            words.spoken(bench, page(100)),
        )
        assertEquals("Two people talk\nRoom: A hum\nBehind: A long high tone, far away", words.spoken(bench, page(0)))
    }

    @Test
    fun theReaderHasAWordForEverythingInThreeLanguages() {
        for (language in languages) {
            val words = Words.of(language)
            val said = listOf(Page(), Page(listOf(left, hum, tone), something = true)).map { words.spoken(bench, it) }
            val places = listOf(0L, 9_500L, 83_400L).map(words::spokenPlace)
            for (line in said + places) assertFalse('<' in line || '{' in line, "$language: $line")
        }
        assertEquals("Minute 1, second 23.4", Words.of("en").spokenPlace(83_400L))
    }

    @Test
    fun aRunningStripLeavesShortSoundsTimeToBeReadAndARestingOneIsExact() {
        val alone = Mix(voice = 0, room = 0)
        assertEquals(listOf(all, knock), bench.page(3_200L, true, alone).plain)
        assertEquals(listOf(all), bench.page(3_200L, false, alone).plain)
        assertEquals(listOf(all), bench.page(3_400L, true, alone).plain, "seven signs are read by then")
        assertEquals(listOf(all, tone), bench.page(2_200L, true, alone).plain)
        val hidden = bench.page(3_200L, true, Mix(room = 0))
        assertEquals(Page(listOf(all, left, right)), hidden, "a hidden sound leaves nothing behind")
    }

    @Test
    fun aNewSoundTakesThePlaceOfTheOneBefore() {
        val next = SoundMark("next", 3_150L, 5_000L, "Steps", 3)
        val more = SoundBench(bench.note, bench.file, bench.lengthMs, bench.layers, bench.marks + next)
        assertEquals(listOf(all, next), more.page(3_200L, true, Mix(voice = 0, room = 0)).plain)
    }

    @Test
    fun ofTwoShortSoundsInOnePlaceTheLaterOneIsRead() {
        val click = SoundMark("click", 3_110L, 3_150L, "A click", 3)
        for (marks in listOf(listOf(all, knock, click), listOf(all, click, knock))) {
            val two = SoundBench(bench.note, bench.file, bench.lengthMs, bench.layers, marks)
            assertEquals(listOf(all, click), two.page(3_200L, true, Mix(voice = 0, room = 0)).plain)
        }
    }

    private companion object {
        val languages = listOf("hi-Latn", "hi", "en")
    }
}
