package studio.script.compiler.bind

import org.junit.Test
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.script.compiler.CheckedSeason
import studio.script.compiler.checkSeason
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.SuspectTable
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SuspectsReaderTest {
    private fun suspects(vararg changes: Pair<String, String>) = WrittenTitle().change(SUSPECTS, *changes)

    private fun WrittenTitle.nights(vararg met: Pair<String, String>): List<Set<List<String>?>> {
        assertEquals(emptyList(), faults())
        return season().episodes.map { it.pack }.nights(
            met.associate { (name, line) ->
                name to
                    { read -> read.any { line in it } }
            },
        )
    }

    private fun CheckedSeason.names() = questions().map { night -> night.map { it.names() } }

    private fun CheckedSeason.questions() = episodes.map { it.pack.interactions.filter { ask -> ask.isNight() } }

    @Test
    fun heIsAskedAboutThoseHeKnows() {
        val nights = suspects().nights(TARN to "Not me", WICK to "Nor me", NUMBER to BLUE)
        assertEquals(listOf(setOf(listOf(TARN, WICK)), setOf(ALL), setOf(ALL), setOf(null)), nights)
    }

    @Test
    fun nobodyIsOfferedOnARoadThatNeverMetHim() {
        val one = suspects(WICK_SAID to WICK_LEFT).nights(TARN to "Not me", WICK to "And I heard", NUMBER to BLUE)
        assertEquals(
            listOf(setOf(null), setOf(ALL, listOf(TARN, NUMBER)), setOf(ALL, listOf(TARN, NUMBER)), setOf(null)),
            one,
        )
        val apart = suspects(WICK_SAID to WICK_LEFT, TARN_SAID to TARN_LEFT)
        val two = apart.nights(TARN to "Then the list", WICK to "And I heard", NUMBER to BLUE)
        assertEquals(setOf(listOf(TARN, NUMBER), listOf(WICK, NUMBER)), two[SECOND])
    }

    /** Whoever is gone for good on one road is no longer asked about there. */
    @Test
    fun nobodyIsOfferedOnceHisEndHasCome() {
        val gone = suspects(WICK_SAID to "$WICK_SAID\nuntil = $WICK_LEFT")
        assertEquals(emptyList(), gone.faults())
        val met: Map<String, (Set<String>) -> Boolean> =
            mapOf(
                TARN to { read -> read.any { "Not me" in it } },
                WICK to { read -> read.any { "Nor me" in it } && read.none { "And I heard" in it } },
                NUMBER to { read -> read.any { BLUE in it } },
            )
        val nights =
            gone
                .season()
                .episodes
                .map { it.pack }
                .nights(met)
        assertEquals(setOf(ALL, listOf(TARN, NUMBER)), nights[SECOND])
    }

    @Test
    fun aConditionOfTheScriptCanStandForTheMeeting() {
        val asked = suspects(WICK_SAID to "\"flag WICK-QUIET\"")
        assertEquals(emptyList(), asked.faults())
        val names = asked.season().questions().map { night -> night.map { it.names() } }
        val some = listOf(TARN, NUMBER)
        assertEquals(listOf(listOf(listOf(TARN, WICK)), listOf(some, ALL, some)), names.take(names.size.dec().dec()))
    }

    /** A card that opens by itself, with no reply, nothing right or wrong, and at most the flag of the name. */
    @Test
    fun theQuestionSaysNothingAndSetsOnlyTheFlag() {
        val season = suspects(BLUE_LINE to "$BLUE_LINE\nflag = \"NAMED_IT\"\nname = \"The number\"").season()
        val night = season.questions()[SECOND].single()
        assertEquals(
            listOf(Presentation.CARD, Resolution.COMMIT, "Whom do you suspect tonight?"),
            listOf(night.present, night.resolve, night.prompt),
        )
        assertEquals(listOf(TARN, WICK, "The number", "Nobody yet"), night.options.map { it.label })
        assertEquals(
            listOf(emptyList(), emptyList(), listOf(FlagId("NAMED_IT")), emptyList()),
            night.options.map { it.flags },
        )
        assertTrue(
            night.options.all {
                it.say == null && it.outcome.isEmpty() && it.pins.isEmpty() &&
                    it.meters.isEmpty()
            },
        )
        assertTrue(night.options.all { it.result == night.options.last().result })
    }

    @Test
    fun everyPackKnowsWhoStandsBehindItsOwnNames() {
        val packs = suspects(TOLD to "").season().episodes.map { it.pack }
        val people =
            packs.map {
                SuspectTable.TABLE
                    .of(it)
                    ?.nights
                    ?.single()
                    ?.people
                    ?.map(ContactId::value)
            }
        assertEquals(
            listOf(listOf("tarn", "wick"), listOf("tarn", "wick", "sedge"), listOf("tarn", "wick", "sedge"), null),
            people,
        )
        for (pack in packs.dropLast(ONE)) {
            val night = checkNotNull(SuspectTable.TABLE.of(pack)).nights.single()
            assertTrue(pack.interactions[night.interaction].isNight())
        }
        assertTrue("sedge" !in "${packs.first().direction["suspects"]}")
    }

    /** The question is all that the file adds. Without it the packs are what they were before there was such a file. */
    @Test
    fun withoutTheFileNothingChanges() {
        val with = suspects(TOLD to "").season().episodes.map { it.pack }
        val without =
            WrittenTitle()
                .remove(SUSPECTS)
                .season()
                .episodes
                .map { it.pack }
        for ((one, other) in with.zip(without)) {
            assertNull(SuspectTable.TABLE.of(other))
            assertEquals(other.interactions, one.interactions.filterNot { it.isNight() })
            assertEquals(other.ops.last(), one.ops.last())
            assertEquals(other.ops.dropLast(ONE), one.ops.take(other.ops.size.dec()))
            // The structure as it was with the papers of the whole season counts the new question too.
            assertEquals(other.direction - FORMER, one.direction - FORMER - SuspectTable.TABLE.name)
            assertEquals(other.tables, one.tables)
        }
        assertEquals(with.last(), without.last())
    }

    @Test
    fun theScriptMayAskFromTheNextEveningOnWhomHeNamed() {
        val named = suspects("contact = \"wick\"" to "contact = \"wick\"\nflag = \"NAMED_WICK\"")
        named.change(THIRD_STORY, "% IF WICK |" to "% IF NAMED_WICK |")
        assertEquals(emptyList(), named.faults())
        named.change(SUSPECTS, BLUE_LINE to "'e3 message(floor, 08:31, \"It is quiet here\")'")
        assertEquals(emptyList(), named.faults(), "a line that only a name of the first night brings")
        val third = named.season().questions()[THIRD_NIGHT]
        assertEquals(setOf(ALL, listOf(TARN, WICK)), third.map { it.names() }.toSet())
        val early =
            named.change(
                FIRST_STORY,
                "@ Tarn\n" to "% IF NAMED_WICK | Too early\n+ P04 | A bus ticket | Line 7.\n% END\n@ Tarn\n",
            )
        assertTrue(early.faults().any { "No option sets NAMED_WICK in this or an earlier episode" in it })
    }

    /**
     * The other season has a first evening too. It neither asks about these people nor misses them, and an end that
     * comes only there ends nothing here.
     */
    @Test
    fun aSuspectStaysInHisSeason() {
        val title = twoSeasons("'e4 message(olm, 08:41" to "'s1 e4 message(olm, 08:41").write(SUSPECTS, TWO_SEASONS)
        val (first, second) =
            title.source.manifest.seasons
                .map { checkSeason(title.source, it) }
        assertEquals(emptyList(), title.faults())
        assertEquals(listOf(listOf(listOf(TARN, WICK)), listOf(ALL)), first.names().take(TWO))
        assertEquals(listOf(emptyList()), second.questions())
        assertEquals(emptyList(), second.problems.map { it.shown() }.filterNot { "Failed hook" in it })
    }

    /** The number of its episode stands behind the name of the season, and the script may not ask before that night. */
    @Test
    fun aFlagOfTheNightWaitsForItsEveningInTwoSeasonsToo() {
        val branch = "% IF NAMED_IT | He named the number\n"
        val later = twoSeasons("'e4 message(olm, 08:41" to "'s1 e4 message(olm, 08:41").write(SUSPECTS, TWO_SEASONS)
        later.change(THIRD_STORY, "08:55 Olm" to "${branch}08:55 Olm", "! 08:59" to "% END\n! 08:59")
        assertEquals(emptyList(), later.faults())
        val early = twoSeasons("'e4 message(olm, 08:41" to "'s1 e4 message(olm, 08:41").write(SUSPECTS, TWO_SEASONS)
        early.change(SECOND_STORY, "! 08:58" to "$branch@ Olm\n08:57 Olm: Well.\n% END\n! 08:58")
        val tooEarly = "e2.story:34 No option sets NAMED_IT in this or an earlier episode."
        assertEquals(listOf(tooEarly), early.faults())
    }

    /** A warning of an evening is told once, and its question is asked all the same. */
    @Test
    fun aWarningStopsNothing() {
        val pattern = "Tag (?<n>\\d+) · (?<text>.+)"
        val series = "[[cardSeries]]\nid = \"tag\"\nlabel = \"Tag\"\npattern = '$pattern'\ntotal = 2\n"
        val gap =
            suspects()
                .change("title.toml", "\n[vocab]" to "$series\n[vocab]")
                .change(FIRST_STORY, "@ Tarn\n" to "* Tag 2 · The second one\n@ Tarn\n")
                .season()
        assertEquals(ONE, gap.problems.count { "Expected card 1" in it.message }, "${gap.problems}")
        assertEquals(ONE, gap.questions().first().size)
    }

    @Test
    fun everyFaultHasItsLine() {
        assertEquals(expected, expected.keys.associateWith { bad.getValue(it).faults().joinToString() })
    }

    private val bad =
        mapOf(
            "nobody in the cast" to suspects("contact = \"wick\"" to "contact = \"wik\""),
            "himself" to suspects("contact = \"wick\"" to "contact = \"ash\""),
            "two of one name" to suspects("contact = \"wick\"" to "contact = \"wick\"\nname = \"Tarn\""),
            "called like nobody" to suspects("contact = \"wick\"" to "contact = \"wick\"\nname = \"Nobody yet\""),
            "too late" to suspects(BLUE_LINE to "'e4 pin(P11)'", "until = " to "# "),
            "over before it begins" to
                suspects("until = 'e4 message(unknown, 08:31, \"My name is Sedge\")'" to "until = $WICK_SAID"),
            "twice" to suspects("contact = \"sedge\"" to "contact = \"tarn\""),
            "no flag tells" to
                suspects(WICK_SAID to "'e3 message(floor, 08:31, \"I found the copy\")'")
                    .remove(THREADS)
                    .change(THIRD_STORY, "{SHOP}" to "{SHOP} {WICK}"),
            "no words" to suspects("Whom do you suspect tonight?" to " "),
            "no such line" to suspects("Nor me" to "Nor you"),
        )

    private val nowhere =
        "stands in no question: the last evening asks nothing, " +
            "and on the others he is not there yet, no longer there, or the only one."
    private val expected =
        mapOf(
            "nobody in the cast" to "suspects.toml:9 This title has no 'wik'. Did you mean 'wick'?",
            "himself" to "suspects.toml:8 He cannot suspect himself.",
            "two of one name" to "suspects.toml:8 Somebody else is called \"Tarn\" too. Give one a name of his own.",
            "called like nobody" to
                "suspects.toml:8 Somebody else is called \"Nobody yet\" too. Give one a name of his own.",
            "too late" to "suspects.toml:12 \"+44 072\" $nowhere",
            "over before it begins" to "suspects.toml:12 \"+44 072\" $nowhere",
            "twice" to
                "suspects.toml:12 \"Tarn\" stands twice in one question. Let the first end before the second begins.",
            "no flag tells" to
                "suspects.toml:8 \"Wick\" is known to some at the end of episode 3 and not to others, " +
                "and no flag tells which. Take a moment that everybody sees, or one with a flag. " +
                "For example: e1 line 26 > Wick, with the second key, then e3 line 22 > The one from the workshop",
            "no words" to "suspects.toml:1 The question and the last thing he can say to it need words",
            "no such line" to
                "suspects.toml:10 Anchor not found. Nearest candidates line 8\nNor me. I will bring the copy, if I can find it.",
        )

    private companion object {
        const val FORMER = "episode.former"
        const val SECOND = 1
        const val TWO = 2
        const val THIRD_NIGHT = 2
        const val TARN = "Tarn"
        const val WICK = "Wick"
        const val NUMBER = "+44 072"
        const val BLUE = "looking for something blue"
        val ALL = listOf(TARN, WICK, NUMBER)
        const val TARN_SAID = "'e1 message(floor, 08:42, \"Not me\")'"
        const val WICK_SAID = "'e1 message(floor, 08:43, \"Nor me\")'"
        const val BLUE_LINE = "'e2 message(unknown, 08:50, \"You are looking for something blue\")'"
        const val WICK_LEFT = "'e2 message(floor, 08:36, \"And I heard who said my name\")'"
        val TWO_SEASONS =
            """
            ask = "Whom do you suspect tonight?"
            nobody = "Nobody yet"

            [[suspect]]
            contact = "tarn"
            from = 's1 e1 message(floor, 08:42, "Not me")'

            [[suspect]]
            contact = "wick"
            from = 's1 e1 message(floor, 08:43, "Nor me")'

            [[suspect]]
            contact = "sedge"
            from = 's1 e2 message(unknown, 08:50, "You are looking for something blue")'
            until = 's2 e1 message(floor, 08:42, "Not me")'
            flag = "NAMED_IT"
            """.trimIndent()
        const val TARN_LEFT = "'e2 message(floor, 08:36, \"Then the list is wrong\")'"
    }
}
