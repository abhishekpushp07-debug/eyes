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
            WordReasons(phone = PhoneSays(silent = true)),
            WordReasons(phone = PhoneSays(reader = true)),
        )) {
            assertTrue(reason.copy(asked = false).shown, "$reason")
        }
    }

    @Test
    fun aSmudgeTellsNothingButThatItIsThere() {
        val covered = listOf(1_600L, 2_500L, 3_050L).map { bench.page(it, Mix()) }
        val same = Page(listOf(all, left, right), something = true)
        assertEquals(setOf(same), covered.toSet(), "two sounds, one sound, a long or a short one")
        val muted = Mix(room = 0, behind = 0)
        assertEquals(Page(listOf(all, left, right)), bench.page(1_600L, muted), "a muted layer is no secret")
        for (language in languages) {
            val lines = Words.of(language).spoken(bench, same).lines()
            assertEquals(4, lines.size)
            assertEquals(Words.of(language).text(P62Words.SOMETHING), lines.last())
        }
    }

    @Test
    fun whenTheVoiceGoesTheWordsOfWhatWasBehindItStandThere() {
        fun page(voice: Int) = bench.page(1_600L, Mix(voice = voice))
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

    /** The strip runs from its beginning to [toMs], a frame after the other, and at each place the faders stand as [mix] says. */
    private fun SoundBench.ran(
        toMs: Long,
        mix: (Long) -> Mix,
    ): Page {
        val caught = Caught(this)
        return (0L..toMs step 16).fold(Page()) { _, at -> caught.page(at, true, mix(at)) }
    }

    private fun with(vararg marks: SoundMark) =
        SoundBench(bench.note, bench.file, bench.lengthMs, bench.layers, marks.toList())

    private val alone = Mix(voice = 0, room = 0)

    @Test
    fun aRunningStripLeavesShortSoundsTimeToBeReadAndARestingOneIsExact() {
        assertEquals(listOf(all, knock), bench.ran(3_200L) { alone }.plain)
        assertEquals(listOf(all), bench.page(3_200L, alone).plain)
        assertEquals(listOf(all), bench.ran(3_400L) { alone }.plain, "seven signs are read by then")
        assertEquals(listOf(all, tone), bench.ran(2_200L) { alone }.plain)
        assertEquals(listOf(all), bench.ran(2_450L) { alone }.plain, "it stood there since it began")
        val hidden = bench.ran(3_200L) { Mix(room = 0) }
        assertEquals(Page(listOf(all, left, right)), hidden, "a hidden sound leaves nothing behind")
    }

    /** The gift of `docs/sound-bench.md`: in a pause of a quarter of a second an ear catches what lies behind the voice. */
    @Test
    fun whatAPauseGivesAwayCanBeReadAlthoughTheVoiceIsBack() {
        val before = SoundMark("before", 0L, 4_000L, "I am late", 0)
        val after = SoundMark("after", 4_250L, 9_000L, "Again?", 0)
        val wheels = SoundMark("wheels", 3_000L, 6_000L, "Wheels on a rail", 3)
        val pause = with(before, after, wheels)
        assertEquals(Page(emptyList(), true), pause.ran(4_112L) { Mix() })
        assertEquals(Page(listOf(wheels), true), pause.ran(4_144L) { Mix() })
        assertEquals(
            Page(listOf(after, wheels), true),
            pause.ran(4_800L) { Mix() },
            "something is behind the voice still",
        )
        assertEquals(Page(listOf(after), true), pause.ran(4_944L) { Mix() }, "sixteen signs are read by then")
        assertEquals(Page(listOf(after), true), pause.page(4_800L, Mix()), "where it rests there is no pause")
        val twice = SoundMark("then", 4_250L, 5_000L, "Again?", 0)
        val last = SoundMark("last", 5_250L, 9_000L, "Again?", 0)
        assertEquals(
            listOf(last, wheels),
            with(before, twice, last, wheels).ran(5_600L) { Mix() }.plain,
            "each pause anew",
        )
    }

    @Test
    fun whoTurnsTheVoiceDownTooLateHasNotHeardWhatWasBehindIt() {
        val voice = SoundMark("voice", 0L, 9_000L, "I am late", 0)
        val horn = SoundMark("horn", 5_000L, 5_400L, "A horn, far away", 3)
        val covered = with(voice, horn)
        assertEquals(Page(), covered.ran(5_600L) { if (it < 5_408L) Mix() else Mix(voice = 0) })
        assertEquals(listOf(horn), covered.ran(5_600L) { if (it < 5_300L) Mix() else Mix(voice = 0) }.plain)
    }

    @Test
    fun whoPutsTheStripElsewhereLeavesTheWordsBehind() {
        val caught = Caught(bench)

        fun at(ms: Long) = caught.page(ms, true, alone).plain
        assertEquals(listOf(listOf(all, knock), listOf(all, knock)), listOf(at(3_090L), at(3_106L)))
        assertEquals(listOf(all), at(2_990L), "back")
        assertEquals(listOf(listOf(all, knock), listOf(all)), listOf(at(3_090L), at(4_200L)), "far ahead")
        assertEquals(listOf(listOf(all), listOf(all)), listOf(at(900L), at(2_250L)), "nobody hears what he jumps over")
        assertEquals(
            listOf(all),
            listOf(at(3_090L), caught.page(3_106L, false, alone).plain, at(3_122L)).last(),
            "it rested",
        )
    }

    /** A strip that has run up to [atMs] and still runs, with its words. */
    private fun ran(
        atMs: Long,
        by: By,
        fromMs: Long = 0L,
    ): BenchDesk {
        val desk = BenchDesk(bench, fromMs)
        desk.open { _, at -> QuietAudio(at) }
        desk.by = by
        desk.press()
        for (at in fromMs..atMs step 16) {
            desk.reel.follow(at)
            desk.caught.page(at, true, alone)
        }
        return desk
    }

    /**
     * The tone begins at 1.0 and the knock at 3.0. Whoever reads of one and presses is late by as long as he reads, and means its
     * beginning all the same.
     */
    @Test
    fun whoGoesByWordsStopsWhereTheyBegan() {
        fun stopped(
            atMs: Long,
            by: By = By.WORDS,
            fromMs: Long = 0L,
            stop: BenchDesk.() -> Unit = BenchDesk::press,
        ) = ran(atMs, by, fromMs).apply(stop)
        assertEquals(3_003L, stopped(3_600L).reel.placeMs)
        assertEquals(3_000L, stopped(3_600L) { pin() }.mark.pinMs)
        assertEquals(3_003L, stopped(3_600L) { lay(knownHours.first()) }.clock?.laidAtMs, "an hour, too")
        assertEquals(3_600L, stopped(3_600L, By.EAR).reel.placeMs, "an ear is on time")
        assertEquals(3_104L, stopped(3_104L, fromMs = 2_512L).reel.placeMs, "nobody can have read that yet")
        assertEquals(3_003L, stopped(3_200L).reel.placeMs, "of two it is the later one")
        assertEquals(1_003L, stopped(2_880L).reel.placeMs, "twenty-six signs, and the way of the thumb")
        assertEquals(1_003L, stopped(3_104L).reel.placeMs, "he has read of the tone and cannot have read of the knock")
        assertEquals(4_800L, stopped(4_800L).reel.placeMs, "that was something else")
        assertEquals(3_600L, stopped(3_600L, fromMs = 3_040L).reel.placeMs, "it stood there before the strip ran")
    }

    /**
     * He has words and may hear as well. A pause leaves him where he stopped it, and only his mark means the beginning of what he
     * has read. Whoever touches anything after the pause means what he sees then.
     */
    @Test
    fun whoeverHasBothStopsWhereHeWillAndMarksWhereTheWordsBegan() {
        fun paused(then: BenchDesk.() -> Unit) = ran(3_600L, By.BOTH).apply { press() }.apply(then)
        assertEquals(3_600L, paused { }.reel.placeMs)
        assertEquals(3_000L to 3_000L, paused { pin() }.run { mark.pinMs to reel.placeMs })
        assertEquals(3_000L, ran(3_600L, By.BOTH).apply { pin() }.mark.pinMs, "without a pause before it")
        assertEquals(3_700L, paused { reel.move(3_700L) }.apply { pin() }.mark.pinMs)
        assertEquals(3_600L, paused { set(Hands(room = 40f)) }.apply { pin() }.mark.pinMs)
        assertEquals(
            3_600L,
            ran(3_600L, By.EAR)
                .apply { press() }
                .apply { pin() }
                .mark.pinMs,
        )
    }

    @Test
    fun aNewSoundTakesThePlaceOfTheOneBefore() {
        val next = SoundMark("next", 3_150L, 5_000L, "Steps", 3)
        assertEquals(listOf(all, next), with(*bench.marks.toTypedArray(), next).ran(3_200L) { alone }.plain)
    }

    @Test
    fun ofTwoShortSoundsInOnePlaceTheLaterOneIsRead() {
        val click = SoundMark("click", 3_110L, 3_150L, "A click", 3)
        assertEquals(listOf(all, click), with(all, knock, click).ran(3_200L) { alone }.plain)
        assertEquals(listOf(all, click), with(all, click, knock).ran(3_200L) { alone }.plain)
    }

    /** His phone writes down what is said, or he has pressed "Aa" himself: as long as he lets the words stand there he answers to them. */
    @Test
    fun whoAsksForWordsGoesByThemTooAndWhoHearsNothingByThemAlone() {
        val captions = PhoneSays(captions = true)
        assertEquals(
            listOf(By.WORDS, By.BOTH, By.EAR, By.BOTH, By.EAR, By.EAR),
            listOf(
                WordReasons(phone = PhoneSays(silent = true)),
                WordReasons(phone = captions),
                WordReasons(phone = captions, asked = false),
                WordReasons(asked = true),
                WordReasons(phone = PhoneSays(reader = true)),
                WordReasons(readsNotes = true),
            ).map { it.by },
        )
    }

    private companion object {
        val languages = listOf("hi-Latn", "hi", "en")
    }
}
