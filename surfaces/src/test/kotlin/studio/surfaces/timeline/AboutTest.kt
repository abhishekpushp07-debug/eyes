package studio.surfaces.timeline

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.words.P67Words
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Some people do not look at a clock when something happens. Read letter by letter, for a picture proves no number. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class AboutTest {
    private val kit get() = minuteOf("21:07").minutes

    @AfterTest
    fun hisLettersAreSmallAgain() = RuntimeEnvironment.setFontScale(SMALL)

    @Test
    fun paleInkReachesOverTheMinutesThatMayBeMeant() {
        val view = NightView(night("door 20:00", "kit 21:07 ~10", "row 21:40-22:20 ~5", "boat 23:00"))
        TouchedBoard(view).play {
            val bare = ink(minuteOf("20:30").minutes)
            for (minute in listOf(kit - WITHIN, kit + WITHIN, minuteOf("21:37").minutes, minuteOf("22:23").minutes)) {
                assertNotEquals(bare, ink(minute))
            }
            val far = listOf(kit - BEYOND, kit + BEYOND, minuteOf("21:33").minutes, minuteOf("22:28").minutes)
            for (minute in far) assertEquals(bare, ink(minute))
            assertNotEquals(ink(kit), ink(kit + WITHIN))
        }
    }

    /** Whatever he holds, before and after the clock is turned and on its way. */
    @Test
    fun onTheLineNoTimeOfTheirsStandsBare() =
        everyReader { language, reader ->
            val view = NightView(vague(language, *OTHERS))
            TouchedBoard(view, still = true, language).play {
                pass(SETTLES)
                for (time in listOf(
                    "21:07",
                    "21:36",
                )) {
                    assertTrue(told().says(language, time), "$reader $time: ${told()}")
                }
                view.everyHold { held ->
                    pass(SETTLES)
                    assertEquals(emptyList(), told().bare(language), "$reader, ${view.name(held)}: ${told()}")
                    assertEquals(emptyList(), written().cut(), "$reader, ${view.name(held)}")
                    if (held is NightRow.Bare) told().hasLength(language, held)
                }
            }
        }

    /** Hours, minutes and the word of doubt need more lines than any other words here. */
    @Test
    fun besideOtherThreadsNoLengthLosesItsEnd() =
        everyReader { language, reader ->
            TouchedBoard(NightView(vague(language, *OTHERS)), still = true, language).play {
                for ((minutes, sure) in listOf(LONG, LONGEST).flatMap { listOf(it to true, it to false) }) {
                    assertTrue(!words.length(minutes, sure).hasVisualOverflow, "$reader, $minutes minutes, $sure")
                }
            }
        }

    /** One thread alone has room for the words of its papers and for both ends of a stay. */
    @Test
    fun aThreadAloneSaysBothEndsOfAStay() =
        everyReader { language, reader ->
            val view = NightView(vague(language))
            TouchedBoard(view, still = true, language).play {
                pass(SETTLES)
                assertTrue(about(language, "21:07") in told(), "$reader: ${told()}")
                assertTrue(about(language, "23:23 – 23:54") in told(), "$reader: ${told()}")
                view.everyHold { held ->
                    pass(SETTLES)
                    assertEquals(emptyList(), told().bare(language), "$reader, ${view.name(held)}: ${told()}")
                    assertEquals(emptyList(), written().cut(), "$reader, ${view.name(held)}")
                }
            }
        }

    /** Read by the eye and by a reader that speaks: both are in what is told. */
    @Test
    fun inTheListNoTimeOfTheirsStandsBare() =
        everyReader { language, reader ->
            val view = NightView(vague(language, *OTHERS))
            Glass(still = true, language).show({ nightList(view) }) {
                view.everyHold { held ->
                    pass()
                    assertEquals(emptyList(), told().bare(language), "$reader, ${view.name(held)}: ${told()}")
                    assertEquals(emptyList(), written().cut(), "$reader, ${view.name(held)}")
                }
            }
        }

    /** Door and boat looked at a clock. The third did not, and may have meant a minute between them. */
    @Test
    fun aSilenceBetweenTwoClocksIsNoSurerThanWhoStandsBehindThem() {
        val reaches = listOf("20:25 ~7", "20:10-20:28 ~4", "22:00 ~9")
        val ends = listOf("20:25 ~6", "20:10-20:28 ~3", "22:00 ~8")
        val (about, sure) =
            listOf(reaches, ends).map { kits ->
                kits.map { kit ->
                    val view = NightView(night("door 20:31", "kit $kit", "boat 21:52"))
                    view.night.says(view.plan.rows().first { it is NightRow.Bare })
                }
            }
        assertEquals(setOf("Nothing from 20:31 to 21:52, about 1 hour 21 minutes"), about.toSet())
        assertEquals(setOf("Nothing from 20:31 to 21:52, 1 hour 21 minutes"), sure.toSet())
    }

    /** By the printed clock the first may have meant a minute of the silence, by the right one no more. */
    @Test
    fun whileAClockTurnsABracketIsAsUnsureAsAtTheLessSureOfItsTimes() {
        val view = NightView(night("kit 20:27 %register ~7", "door 20:31", "boat 21:52", dials = listOf("register -7")))
        view.marks.touch(view.plan.rows().last { it is NightRow.Bare })
        view.take(view.night.dials.single())
        val sure = {
            view.turns
                .now(checkNotNull(view.marks.silence))
                .quiet.isSure
        }
        assertTrue(!sure())
        view.choose(right = true)
        assertTrue(!sure())
        view.turns.lie()
        assertTrue(sure())
    }

    /** Three languages, with small letters and with large ones. */
    private fun everyReader(test: (language: String, reader: String) -> Unit) {
        for (scale in listOf(SMALL, LARGE)) {
            RuntimeEnvironment.setFontScale(scale)
            for (language in listOf("hi-Latn", "hi", "en")) test(language, "$language $scale")
        }
    }

    /** Each row in his hand, then a pile, with the clock as it is printed and set right, and at last on its way. */
    private fun NightView.everyHold(look: (NightRow?) -> Unit) {
        val dial = night.dials.single()
        for (right in listOf(false, true)) {
            take(dial)
            choose(right)
            turns.lie()
            for (row in plan.rows().filter { it !is NightRow.Name }) {
                marks.touch(row)
                look(row)
                marks.touch(Touched.Empty)
            }
            marks.touch(Touched.Knotted(plan.things))
            look(null)
            marks.touch(Touched.Empty)
        }
        marks.touch(plan.rows().last { it is NightRow.Bare && it.quiet.before.note.dial != null })
        take(dial)
        turns.turn(-HALF)
        look(null)
    }

    private fun vague(
        language: String,
        vararg others: String,
    ) = night(
        "door 20:31 @hall",
        "kit 21:07 @yard ~10",
        "boat 21:52 @pier",
        "guard 22:38 @pier",
        "row 22:23-22:54 @gate ~5",
        "book 23:23-23:54 @gate %register ~5",
        *others,
        dials = listOf("register -7"),
        speech = NightSentences(Words.of(language)),
    )

    private fun about(
        language: String,
        said: String,
    ) = Words.of(language).text(P67Words.ABOUT, "time" to said)

    private fun NightView.name(held: NightRow?) = held?.let(night::says) ?: "everything"

    /** The number in the bracket. Somebody else's thread may have no room on the glass now. */
    private fun String.hasLength(
        language: String,
        held: NightRow.Bare,
    ) {
        val length = NightSentences(Words.of(language)).length(held.quiet.gap.minutes)
        assertTrue(length in this || held.lane.name != "mina", "$length: $this")
        if (length in this) assertEquals(!held.quiet.isSure, about(language, length) in this, "$length: $this")
    }

    private fun String.says(
        language: String,
        time: String,
    ) = about(language, time) in this || "~$time" in this

    /** The times and lengths that stand here without a word of doubt although their paper has one. */
    private fun String.bare(language: String): List<String> {
        val (before, after) = about(language, "|").split("|").map { Regex.escape(it) }
        val doubted = Regex("$before($TIME( – $TIME)?|$LENGTH)$after|~$TIME")
        return Regex("$TIME|$LENGTH")
            .findAll(replace(doubted, "?"))
            .map { it.value }
            .filterNot { it in SURE || QUARTER.containsMatchIn(it) || it.substringBefore(' ') in LENGTHS }
            .toList()
    }

    /** A number of which the glass shows only a part. */
    private fun List<Written>.cut() = map { it.words }.filter { line -> "…" in line && line.any(Char::isDigit) }

    private companion object {
        const val SMALL = 1f
        const val LARGE = 1.5f
        const val HALF = 0.5
        const val WITHIN = 8.0
        const val BEYOND = 13.0
        const val SETTLES = 400L
        const val LONG = 81
        const val LONGEST = 708
        const val TIME = """\d\d:\d\d"""
        const val LENGTH = """\d+ (minutes?|मिनट)"""

        /** The rail counts by quarters. No paper here prints one. */
        val QUARTER = Regex(":(00|15|30|45)$")

        /** What the clock is ahead, and the one silence of which everybody is sure. */
        val LENGTHS = setOf("7", "49")
        val OTHERS = arrayOf("lamp 20:52 /otto", "tea 21:36 ~14 @yard /otto", "good 21:19 /phone", "soon 22:08 /phone")
        val SURE = setOf("20:31", "21:52", "22:38", "20:52", "21:19", "22:08")
    }
}
