package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.model.ir.Op
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What each phone has shown, it has shown. Dates are never guessed, and every road is measured like the trunk. */
@Suppress("MagicNumber")
internal class PhoneMinutesTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! Later"
    private val ash = "# PHONE: Ash, from 09:00\n@ Kit\n"
    private val reply = "09:01 Kit: Look.\n" + PhoneRig.REPLY

    @Test
    fun aPhoneIsNeverTakenUpBeforeWhatItHasShown() {
        val late = ash + "09:50 Kit: Late.\n"
        val early = "@ Kit\n09:21 Kit: Early.\n$end"
        val held = rig.errors("$late# PHONE: Ash, from 09:20, the same morning again\n$early")
        assertClock(5, "has already shown 09:50", held)
        val kit = "$late# PHONE: Kit, from 09:05, the same morning again\n@ Ash\n09:06 ME: Here.\n"
        assertClock(8, "has already shown 09:50", rig.errors("$kit# PHONE: Ash, from 09:20\n$early"))
        assertEquals(emptyList(), rig.errors("$kit# PHONE: Ash, from 09:50\n@ Kit\n09:51 Kit: Now.\n$end"))
        assertEquals(emptyList(), rig.errors("$late# PHONE: Ash, from 11:00\n@ Kit\n11:01 Kit: Now.\n$end"))
    }

    /** Two people who hold one phone, one after the other, see the same minutes on it. */
    @Test
    fun aGuestHoldsTheSamePhone() {
        val ashes = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\nguests = [\"nana\"]\n"
        val phones = "$ashes[[phone]]\nid = \"kit\"\nowner = \"kit\"\n"
        val script =
            ash + "09:50 Kit: Late.\n# PHONE: Kit, from 09:55\n@ Ash\n09:56 ME: Here.\n" +
                "# PHONE: Nana, from 09:20, the same morning again\n@ Kit\n09:21 Kit: Early.\n$end"
        assertClock(8, "has already shown 09:50", rig.errors(script, phones))
    }

    @Test
    fun whatAPhoneHasShownOnARoadCountsWhereTheRoadsMeet() {
        val road = ash + reply + "% IF SEEN | yes\n# PHONE: Kit, from 09:30\n@ Ash\n09:40 Ash: Here.\n% END\n"
        val again = "# PHONE: Kit, from 09:20, the same morning again\n@ Ash\n09:21 Ash: Look.\n"
        assertClock(13, "has already shown 09:40", rig.errors("$road$again$end"))
        assertClock(
            14,
            "has already shown 09:40",
            rig.errors("$road% IF SEEN | yes\n${kit("09:20", ", the same morning again")}% END\n$end"),
        )
        assertEquals(emptyList(), rig.errors("$road% IF -SEEN | no\n${kit("09:20")}% END\n$end"))
    }

    /** After an `% END` a phone goes on without a note, and there too it has shown what it has shown. */
    @Test
    fun aLineWithoutANoteOfItsOwnIsAskedToo() {
        val start =
            ash + reply +
                "09:02 Kit: And now?\n? Reply\n- [ok] Fine => Kit: \"Good.\" {FINE}\n- [ok] Bad => Kit: \"Pity.\"\n" +
                "${kit(
                    "09:03",
                )}% IF SEEN | yes\n# PHONE: Ash, from 09:05\n@ Kit\n09:06 Kit: Look.\n${kit("09:30")}% END\n"
        val early = "@ Ash\n09:10 Ash: Early.\n% END\n$end"
        assertClock(25, "has already shown 09:31", rig.errors("$start% IF FINE | fine\n$early"))
        assertEquals(emptyList(), rig.errors("$start% IF -SEEN | no\n$early"))
        assertEquals(emptyList(), rig.errors("$start% IF FINE | fine\n${early.replace("09:10", "09:31")}"))
    }

    /** Whether two flags can stand together is asked of the story and not of their names. */
    @Test
    fun roadsThatNeverMeetAreNotCompared() {
        fun roads(no: String) =
            ash + reply.replace("\"Pity.\"", "\"Pity.\" {$no}") +
                "09:02 Kit: And now?\n? Reply\n- [ok] Fine => Kit: \"Good.\" {FINE}\n- [ok] Bad => Kit: \"Pity.\"\n" +
                "% IF SEEN | yes\n${kit("09:40")}% END\n"
        assertEquals(emptyList(), rig.errors(roads("LEFT") + "% IF LEFT | no\n${kit("09:20")}% END\n$end"))
        assertClock(
            18,
            "has already shown 09:41",
            rig.errors(roads("LEFT") + "% IF FINE | fine\n${kit("09:20")}% END\n$end"),
        )
    }

    @Test
    fun aRoadKeepsTimeLikeTheTrunk() {
        val road = ash + reply + "% IF SEEN | yes\n# PHONE: Kit, from 09:05\n@ Ash\n08:06 Ash: Here.\n% END\n$end"
        assertEquals(listOf(ProblemCode.SEMANTIC_CLOCK_BACK), rig.errors(road).map { it.code })
        // The same person on the same road twice: the second IF goes on where the first one ended.
        val twice =
            ash + reply + "% IF SEEN | yes\n${kit("09:30")}% END\n% IF SEEN | yes\n@ Kit\n%s Kit: Back.\n% END\n$end"
        assertClock(15, "line 8 runs until 09:31", rig.errors(twice.replace("%s", "09:10")))
        assertEquals(emptyList(), rig.errors(twice.replace("%s", "09:31")))
        assertEquals(emptyList(), rig.errors(twice.replace("%s", "09:10").replaceFirst("IF SEEN", "IF -SEEN")))
    }

    /** On the long road the hour lies on the next day, on the short one on this day. */
    @Test
    fun aDateThatDependsOnTheRoadIsRefused() {
        fun after(note: String) =
            rig.errors(
                "$ash$reply% IF SEEN | yes\n# PHONE: Kit, from 20:00\n@ Ash\n20:06 Ash: Here.\n% END\n" +
                    "# PHONE: Nana, $note\n@ Kit\n$end",
            )
        assertClock(13, "until 20:06 on another phone", after("from 09:10"))
        assertClock(13, "1 Jan 2030 or 2 Jan 2030", after("from 09:10"))
        assertEquals(emptyList(), after("from 09:10, the next day"))
        assertEquals(emptyList(), after("from 20:10"))
        assertEquals(emptyList(), after("from 11:00, the same day again"))
    }

    @Test
    fun anAwayBlockBeginsAfterWhatThePhoneHasShown() {
        fun away(from: String) =
            rig.errors(
                ash + "09:01 Kit: One.\n09:15 Kit: Two.\n# PHONE: Kit, from 09:20\n@ Ash\n09:21 ME: Yes.\n" +
                    "# PHONE: Ash, from 09:30\n# AWAY: $from to 09:30\n@ Kit\n09:16 Kit: Meanwhile.\n# AWAY END\n" +
                    "@ Kit\n09:31 Kit: Now.\n$end",
            )
        assertClock(10, "has already shown 09:15", away("09:00"))
        assertEquals(emptyList(), away("09:15"))
    }

    @Test
    fun aDateThatCouldBeTwoIsRefused() {
        fun day(
            last: String,
            note: String,
        ) = "# PHONE: Ash, from 23:50\n@ Kit\n23:52 Kit: Look.\n$last Kit: Still.\n# PHONE: Kit, $note\n@ Ash\n$end"

        fun date(script: String) =
            rig
                .played(script)
                .second.ops
                .filterIsInstance<Op.Sys>()
                .last()
                .at
                ?.date
                .toString()
        assertEquals("2 Jan 2030", date(day("00:30", "from 07:00, the next morning")))
        assertEquals("3 Jan 2030", date(day("08:30", "from 09:00, the next morning")))
        assertEquals("3 Jan 2030", date(day("05:30", "from 05:00, the next morning")))
        assertEquals("3 Jan 2030", date(day("08:30", "from 20:00, the next evening")))
        assertEquals("3 Jan 2030", date(day("00:30", "from 10:00, the next day")))
        assertEquals("2 Jan 2030", date(day("00:30", "from 10:00, later the same day")))
        for (words in listOf("from 07:00, the next morning" to "05:30", "from 20:00, the next evening" to "00:30")) {
            val faults = rig.errors(day(words.second, words.first))
            for (part in listOf("2 Jan 2030", "3 Jan 2030", "'later the same day'", "'the next day'")) {
                assertClock(6, part, faults)
            }
        }
        val night =
            rig.errors(
                "# PHONE: Ash, from 09:00\n@ Kit\n23:00 Kit: Look.\n# PHONE: Kit, from 01:00, the next night\n@ Ash\n$end",
            )
        assertClock(5, "2 Jan 2030 or 3 Jan 2030", night)
    }

    /** The evening before cannot be told from the evening ahead once the phone was taken up after midnight. */
    @Test
    fun aMinuteFromBeforeMidnightNeedsItsBlock() {
        fun late(line: String) =
            rig.errors(
                "# PHONE: Ash, from 23:50\n@ Kit\n23:52 Kit: Look.\n# PHONE: Kit, from 00:10\n@ Ash\n$line Ash: Late.\n$end",
            )
        assertClock(7, "1 Jan 2030 or 2 Jan 2030", late("23:58"))
        assertClock(7, "'# AWAY", late("15:00"))
        assertEquals(emptyList(), late("14:00"))
    }

    private fun kit(
        from: String,
        words: String = "",
    ) = "# PHONE: Kit, from $from$words\n@ Ash\n${from.dropLast(1)}${from.last().inc()} Ash: Here.\n"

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
