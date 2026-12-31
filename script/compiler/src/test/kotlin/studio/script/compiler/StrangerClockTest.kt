package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import studio.script.compiler.emit.Emitter
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import studio.script.model.story.StoryEvents
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** P52.11 and P52.12: hours, dates and blocks as somebody types them who has only read the rules. All were found red. */
@Suppress("MagicNumber")
internal class StrangerClockTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! Later"
    private val kit = "$MORNING# PHONE: Kit, from 09:20\n"
    private val now = "@ Ash\n09:21 Ash: Now.\n$end"

    private fun taken(
        last: String,
        note: String,
    ) = "# PHONE: Ash, from 09:00\n@ Kit\n$last Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n$end"

    /** The date on which Kit's phone is taken up, or null where the writer is told at the line of the note. */
    private fun date(script: String): String? {
        val result = Emitter.prepare(rig.source(script), CompileOptions())
        if (result.compilation.problems.any { it.ref?.line == 5 }) return null
        val pack = assertNotNull(PackCodec.V1.decode(result.files.getValue("s1/e01.pack")).getOrNull())
        val row = pack.ops.filterIsInstance<Op.Sys>().last { it.event.kind == StoryEvents.HANDOVER }
        return row.at?.date.toString()
    }

    /** Without "again" the words are for people, and more than ten hours back the clock takes the next day instead. */
    @Test
    fun theSameDayIsNeverTheNextOne() {
        for (words in listOf(
            "the same morning",
            "the same day",
            "earlier the same day",
            "that morning",
            "today",
            "usi din",
            "उसी दिन",
        )) {
            val day = date(taken("21:30", "from 09:05, $words"))
            assertTrue(day in listOf(null, "1 Jan 2030"), "'$words' is played on $day without a word")
        }
    }

    /** Half past midnight the next night could be this one or the one after. In Hindi it is refused, never guessed. */
    @Test
    fun theNextNightInHindiIsNotGuessed() {
        for (words in listOf("agli raat", "अगली रात", "agli subah", "doosri raat")) {
            assertEquals(null, date(taken("00:30", "from 20:00, $words")), "'$words' is played without a word")
        }
    }

    /** The rules promise that a date which a note cannot set is refused. These go by, and the evening stays 1 January. */
    @Test
    fun aDateIsADateInAnyForm() {
        for (words in listOf(
            "02.01.2030",
            "2/1/2030",
            "2030-01-02",
            "2 जनवरी",
            "Wednesday",
            "on Wednesday evening",
            "doosre din",
            "दूसरे दिन",
            "parson",
        )) {
            val day = date(taken("17:30", "from 18:05, $words"))
            assertTrue(day in listOf(null, "2 Jan 2030"), "'$words' is played on $day without a word")
        }
    }

    /** "The same night" goes on after midnight. He is told that one o'clock is not later than ten to twelve, and no more. */
    @Test
    fun laterTheSameNightLiesBehindMidnight() {
        val script = taken("23:50", "from 01:00, later the same night")
        val fault = rig.errors(script).firstOrNull()?.message ?: return assertEquals("2 Jan 2030", date(script))
        assertContains(fault, "leave 'later the same night' out")
    }

    /** What is wrong, and a way that is right: a form in quotes, or the hour from which on it is. */
    @Test
    fun everyRefusalOfTheClockNamesAWay() {
        val block = "$kit# AWAY: 09:00 to %s\n@ Ash\n%s\n# AWAY END\n$now"
        val visit = "% IF SEEN | yes\n# PHONE: Kit, from 09:30\n@ Ash\n09:40 Ash: Hi.\n% END\n"
        val way = Regex("'#? ?[A-Z:]* ?[^']+'|or later|leave .* out")
        val mute =
            listOf(
                taken("21:15", "from 09:15, the same day again"),
                taken("21:15", "from 18:15, later the same day"),
                block.format("09:30", "09:05 Ash: Up?"),
                block.format("09:20", "08:50 Ash: Up?"),
                "$MORNING$REPLY$visit@ Kit\n09:20 Kit: Back.\n$end",
                "$kit@ Ash\n09:16 Ash: Up?\n$end",
            ).map { rig.errors(it).first().message }.filterNot { way.containsMatchIn(it) }
        assertEquals(emptyList(), mute)
    }

    /** "10:00 lies before 09:40." It does, one day before, and that is what nobody says. */
    @Test
    fun theDateIsNamedWhereTheDateIsWrong() {
        val visit = "% IF SEEN | yes\n# PHONE: Kit, from 09:30, the next day\n@ Ash\n09:40 Ash: Hi.\n% END\n"
        val fault = rig.errors("$MORNING$REPLY$visit@ Kit\n10:00 Kit: Back.\n$end").first()
        assertEquals(14, fault.ref?.line)
        assertContains(fault.message, "2 Jan 2030")
    }

    /** "End the note with 'the next day' or leave such words out." Both are refused with the same sentence. */
    @Test
    fun oneOfTheWaysThatARefusalNamesIsRight() {
        val visit = "% IF SEEN | yes\n# PHONE: Kit, from 09:30, the next day\n@ Ash\n09:40 Ash: Hi.\n% END\n"

        fun after(words: String) = rig.errors("$MORNING$REPLY$visit# PHONE: Nana, from 10:00$words\n@ Ash\n$end")
        val told = after("").first().message
        val ways = listOf(", the next day" to "'the next day'", "" to "leave such words out")
        val named = ways.filter { it.second in told }
        assertTrue(named.isEmpty() || named.any { after(it.first).isEmpty() }, told)
    }

    /** The phone is taken up at 23:50, the first message comes at 00:06. The first glass shows 00:06 of the day before it. */
    @Test
    fun aChapterDoesNotOpenBeforeItsPhoneIsTakenUp() {
        val (_, pack) = rig.played("# PHONE: Ash, from 23:50\n* You sit in the dark.\n@ Kit\n00:06 Kit: Coming.\n$end")
        val taken = StoryInstant(pack.header.date, assertNotNull(StoryClock.parse("23:50").getOrNull()))
        val opens = assertNotNull(pack.firstAuthoredTime)
        assertTrue(opens >= taken, "opens at ${opens.clock} of ${opens.date}")
    }

    /** The block stands one line too high. He reads of an hour that is wrong, of an end that is missing and of one too many. */
    @Test
    fun aBlockAboveItsNoteIsSentUnderIt() {
        val block = "# AWAY: 08:00 to 08:50\n"
        val lines = "@ Ash\n08:10 Ash: Up?\n# AWAY END\n$now"
        for (script in listOf(
            "$block# PHONE: Kit, from 09:20\n$lines",
            "$block@ Ash\n08:10 Ash: Up?\n# AWAY END\n# PHONE: Kit, from 09:20\n$now",
            "$MORNING${block.replace("08:00 to 08:50", "09:02 to 09:10")}# PHONE: Kit, from 09:20\n" +
                lines.replace("08:10", "09:05"),
        )) {
            assertContains(
                rig.errors(script).joinToString("\n") { it.message },
                "under its '# PHONE:' note",
                message = script,
            )
        }
    }

    /** Two blocks cannot both stand right under the note, so he can move them for as long as he likes. */
    @Test
    fun twoBlocksOfOnePhoneAreAskedToBeOne() {
        val two =
            "# AWAY: 09:00 to 09:05\n@ Ash\n09:04 Ash: Up?\n# AWAY END\n# AWAY: 09:06 to 09:15\n@ Nana\n" +
                "09:10 Nana: Rain.\n# AWAY END\n$now"
        val fault = rig.errors("$kit$two").single()
        assertTrue(Regex("(?i)one (?:AWAY )?block|into one").containsMatchIn(fault.message), fault.message)
    }

    /** "09:06 lies outside this block, which runs from 09:15 to 09:05", three times, and never at the line that is wrong. */
    @Test
    fun hoursTheWrongWayRoundAreToldAtTheBlock() {
        val block = "# AWAY: 09:15 to 09:05\n@ Ash\n09:06 Ash: Up?\n09:07 Ash: Up?\n# AWAY END\n$now"
        val told = rig.errors("$kit$block")
        assertEquals(6, told.first().ref?.line, told.joinToString("\n"))
    }

    /** What he answered on her phone is read on the other one. "Mark the other one too" cannot be done to an answer. */
    @Test
    fun anAnswerReadOnTheOtherPhoneIsNoDeadEnd() {
        val ask = "? Reply\n- [ok] Yes => Ash: \"Good.\"\n- [ok] No => Ash: \"Good.\"\n"
        val read =
            "# PHONE: Kit, from 09:10\n# AWAY: 09:00 to 09:09\n@ Ash\n# SAME: M0101\n09:02 Ash: Good.\n" +
                "# AWAY END\n@ Ash\n09:11 Ash: Now.\n$end"
        val alone = rig.errors(MORNING + ask + read).single().message
        if ("answer" in alone) return
        val marked = rig.errors("$MORNING# SAME: M0101\n$ask$read").joinToString("\n") { it.message }
        assertContains(alone, "Mark the other one too")
        assertFalse("above its message" in marked, "First: $alone\nThen: $marked")
    }
}
