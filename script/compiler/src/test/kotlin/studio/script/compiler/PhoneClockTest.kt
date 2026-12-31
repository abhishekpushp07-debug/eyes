package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** One clock across all phones: where a change sets it, and what the writer has to say for it. */
@Suppress("MagicNumber")
internal class PhoneClockTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! 23:59 · Later"

    /** The line of the second note in [taken]. */
    private val noteLine = 5
    private val hour = Regex("[0-9]{2}:[0-9]{2}")

    @Test
    fun onlyAWholePhraseRightAfterTheHourSpeaksOfTheDate() {
        fun day(note: String) =
            rig
                .played(taken(note))
                .second
                .said()
                .last()
        assertEquals("2 Jan 2030, 18:01", day("from 18:00, the next day"))
        assertEquals("1 Jan 2030, 18:01", day("from 18:00, later the same day"))
        assertEquals("1 Jan 2030, 18:01", day("from 18:00, while the next bus leaves"))
        assertEquals("1 Jan 2030, 09:06", day("from 09:05, the same morning again, in the kitchen"))
        for (remark in listOf("lying against the wall", "while the next bus leaves", "the same day, again", "again")) {
            assertClock(5, "just before 17:30", rig.errors(taken("from 09:05, $remark")))
        }
        assertClock(5, "not later than 17:30", rig.errors(taken("from 09:05, later the same day")))
        assertClock(5, "Ten hours are the most", rig.errors(taken("from 17:31, the same evening again")))
    }

    private fun day(words: String) =
        rig
            .played(taken("from 18:00, $words"))
            .second
            .said()
            .last()
            .substringBefore(",")

    /** However a writer puts it, the date is the one he means. */
    @Test
    fun theNextDayHasManyWords() {
        for (words in listOf(
            "the next day at home",
            "the next day – at home",
            "the next evening; at home",
            "in the kitchen, the next day",
            "in the kitchen, with Kit, next morning.",
            "tomorrow",
            "Tomorrow evening",
            "the following day",
            "on the next day",
            "tomorrow, in the kitchen",
        )) {
            assertEquals("2 Jan 2030", day(words), words)
        }
    }

    @Test
    fun wordsThatNameNoDateGoBy() {
        for (words in listOf(
            "in the next room",
            "next door",
            "the next day's work",
            "in the kitchen, the next room",
            "in the kitchen, later the same day",
            "the day before the wedding",
            "two hours later",
            "the last week of school",
            "10 marbles",
        )) {
            assertEquals("1 Jan 2030", day(words), words)
        }
    }

    /** What a note cannot set is told, whatever stands before it. */
    @Test
    fun aDateIsNeverPassedOver() {
        for (words in listOf(
            "the next week",
            "the next town",
            "the next \u0938\u0941\u092c\u0939",
            "next week",
            "on next Monday",
            "the day after",
            "the day after tomorrow",
            "two days later",
            "in the kitchen, a week later",
            "yesterday",
            "last night",
            "3 Jan 2030",
            "January 3rd",
            "at home the next day",
            "at home the same evening again",
            "later the same week",
            "अगले दिन",
            "agli subah",
        )) {
            val fault = rig.errors(taken("from 18:00, $words"))
            assertClock(5, "'${words.removePrefix("in the kitchen, ")}' is no date for a phone", fault)
        }
    }

    @Test
    fun oneNoteHasOneDate() {
        assertClock(5, "'the next year' is no date", rig.errors(taken("from 18:00, the following year")))
        assertClock(5, "is no date for a phone", rig.errors(taken("from 09:05, the same kitchen again")))
        assertEquals(emptyList(), rig.errors(taken("from 09:05, the same hour again")))
        val twice = rig.errors(taken("from 18:00, the next day, later the same day")).first()
        assertEquals(ProblemCode.BIND_INVALID to 5, twice.code to twice.ref?.line)
        assertClock(5, "far before", rig.errors(taken("from 07:00, the same day again at home")))
    }

    /** At half past midnight "tomorrow morning" is what "the next morning" is, and never the day behind it without a word. */
    @Test
    fun tomorrowIsWhatTheNextDayIs() {
        fun night(note: String) =
            "# PHONE: Ash, from 00:10\n@ Kit\n00:30 Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n07:01 Ash: Now.\n! Later"
        val days =
            listOf("tomorrow morning" to "1 Jan 2030", "the next morning" to "1 Jan 2030", "tomorrow" to "2 Jan 2030")
        for ((words, day) in days) {
            val said = rig.played(night("from 07:00, $words")).second.said()
            assertEquals(day, said.last().substringBefore(","), words)
        }
        assertClock(5, "could be 1 Jan 2030 or 2 Jan 2030", rig.errors(night("from 20:00, tomorrow evening")))
    }

    /** Such a note is allowed, for its words may be for people. Whoever meant a date hears that no clock has moved. */
    @Test
    fun aDateWithoutItsHourMovesNoClockAndThatIsTold() {
        fun told(note: String) = rig.problems(taken(note)).filter { it.ref?.line == noteLine }
        for (words in listOf("next week", "2 days later, from his coat", "left on the stairs, yesterday", "अगले दिन")) {
            val word = told(words).single()
            assertEquals(Severity.WARNING, word.severity, words)
            assertContains(word.message, "has no hour")
            assertContains(word.message, "'from 09:00, the next day'")
        }
        for (words in listOf("left on the stairs", "against the wall", "from 18:00, the next day")) {
            assertEquals(emptyList(), told(words), words)
        }
    }

    /** The words need the hour, or the clock would not know where to go. */
    @Test
    fun aPhraseWithoutItsHourIsRefused() {
        for (words in listOf(
            "the same morning again",
            "the next day",
            "the same morning, from 09:05",
            "around 09:20",
            "in the kitchen at 09.20",
        )) {
            val fault =
                rig
                    .errors(
                        "# PHONE: Ash, from 09:00\n@ Kit\n09:15 Kit: Look.\n# PHONE: Kit, $words\n@ Ash\n$end",
                    ).single()
            assertEquals(5, fault.ref?.line)
            assertContains(fault.message, "name, from 09:00")
        }
    }

    @Test
    fun oneNightIsToldOnTwoPhones() {
        fun night(words: String) =
            """
            # PHONE: Ash, from 23:50
            @ Kit
            23:51 Kit: Are you there?
            00:20 Kit: Good night.
            # PHONE: Kit, from 23:55$words
            @ Ash
            23:56 ME: I am at the gate.
            # PHONE: Ash, from 00:30
            @ Kit
            00:31 ME: Still awake?
            """.trimIndent()
        val again = rig.played(night(", the same night again") + "\n! 00:40 · Joe: Later").second.said()
        assertEquals(
            listOf("1 Jan 2030, 23:51", "2 Jan 2030, 00:20", "1 Jan 2030, 23:56", "2 Jan 2030, 00:31"),
            again,
        )
        val later = rig.played(night(", later the same day") + "\n! 00:40 · Joe: Later").second.said()
        assertEquals("2 Jan 2030, 23:56", later[2])
        val unsaid = rig.errors(night(""))
        for (words in listOf("just before 00:20", "'the same night again'", "'later the same day'", "'the next day'")) {
            assertClock(6, words, unsaid)
        }
    }

    @Test
    fun aRoadOverAnotherPhoneCannotBeOvertaken() {
        val late = road("# PHONE: Kit, from 09:30", "09:40 Ash: Here.")
        assertClock(14, "line 8 runs until 09:40", rig.errors(late + "@ Kit\n09:20 Kit: Back.\n$end"))
        assertEquals(emptyList(), rig.errors(late + "@ Kit\n09:40 Kit: Back.\n$end"))
        assertEquals(emptyList(), rig.errors(road("* You wait.", "09:40 Kit: Here.") + "@ Kit\n09:20 Kit: Back.\n$end"))
        // The next change of phone is measured from the later of the two roads as well.
        assertClock(13, "just before 09:40", rig.errors(late + "# PHONE: Nana, from 09:20\n@ Kit\n$end"))
        assertEquals(emptyList(), rig.errors(late + "# PHONE: Nana, from 09:20, the same morning again\n@ Kit\n$end"))
        val rain = rig.played(late + "@ Kit\n* Rain falls.\n09:45 Kit: Back.\n$end").second
        assertEquals(
            "09:40",
            rain.ops
                .filterIsInstance<Op.Narrate>()
                .single()
                .at
                ?.clock
                .toString(),
        )
    }

    @Test
    fun aChangeWithoutAnHourDoesNotTurnTheClockBack() {
        fun next(line: String) =
            rig.errors("# PHONE: Ash, from 09:00\n@ Kit\n09:15 Kit: Look.\n# PHONE: Kit\n@ Ash\n$line\n$end")
        assertClock(7, "'# PHONE: name, from 09:05, the same day again'", next("09:05 Ash: Yes."))
        assertEquals(emptyList(), next("09:15 Ash: Yes."))
    }

    @Test
    fun aRoadInsideAnAwayBlockLiesInItsTime() {
        fun road(minute: String) =
            rig.errors(
                road("* You wait.", "09:07 Kit: Here.").trimEnd() +
                    "\n# PHONE: Nana, from 09:30\n# AWAY: 09:00 to 09:20\n@ Kit\n09:01 Kit: Rain.\n" +
                    "% IF SEEN | yes\n$minute Kit: Look.\n% END\n# AWAY END\n@ Kit\n09:31 Kit: Now.\n$end",
            )
        assertEquals(emptyList(), road("09:10"))
        assertClock(18, "outside this AWAY block", road("11:50"))
    }

    @Test
    fun anAwayBlockOfTheSameDayIsGoodHoweverLongAgo() {
        fun away(
            from: String,
            block: String,
        ) = rig.errors("# PHONE: Ash, from $from\n# AWAY: $block\n@ Kit\n# AWAY END\n@ Kit\n23:58 Kit: Now.\n$end")
        assertEquals(emptyList(), away("21:00", "05:00 to 06:00"))
        assertEquals(emptyList(), away("08:00", "17:00 to 18:00"))
        assertClock(3, "14 hours", away("08:01", "17:00 to 18:00"))
    }

    /** Nothing stands before the first note but the date in the first line of the episode. */
    @Test
    fun theFirstNoteTakesItsDateFromTheEpisode() {
        fun first(words: String) = "# PHONE: Ash, from 23:30$words\n@ Kit\n23:31 Kit: Look.\n$end"
        assertEquals(
            "1 Jan 2030, 23:31",
            rig
                .played(first(", in the hall"))
                .second
                .said()
                .single(),
        )
        for (words in listOf("the same night again", "the next day", "later the same day")) {
            assertClock(2, "Leave '$words' out", rig.errors(first(", $words")))
        }
    }

    private fun taken(note: String) =
        "# PHONE: Ash, from 09:00\n@ Kit\n17:30 Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n${minute(note)} Ash: Yes.\n$end"

    /** One minute after the hour of the note, and after the last line where it has none. */
    private fun minute(note: String): String =
        hour.find(note)?.value?.let { it.dropLast(1) + it.last().inc() } ?: "17:31"

    /** The road opens in line 8 and its END stands in line 12. */
    private fun road(
        first: String,
        last: String,
    ) = """
        # PHONE: Ash, from 09:00
        @ Kit
        09:01 Kit: Look.
        ? Reply
        - [ok] Yes => Kit: "Good." {SEEN}
        - [ok] No => Kit: "Pity."
        % IF SEEN | yes
        $first
        @ ${if (first.startsWith("#")) "Ash" else "Kit"}
        $last
        % END
        """.trimIndent() + "\n"

    private fun EpisodePack.said(): List<String> =
        ops.filterIsInstance<Op.Say>().map { "${it.at?.date}, ${it.at?.clock}" }

    private fun assertClock(
        line: Int,
        words: String,
        problems: List<Problem>,
    ) {
        val problem = problems.firstOrNull()
        assertEquals(ProblemCode.STORY_PHONE_CLOCK to line, problem?.code to problem?.ref?.line, problems.toString())
        assertContains(problem?.message.orEmpty(), words)
    }
}
