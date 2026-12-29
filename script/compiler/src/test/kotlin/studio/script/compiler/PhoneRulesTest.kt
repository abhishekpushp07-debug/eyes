package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.StoryEvents
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The small rules of phones and clocks, each found by breaking it: until then every test stayed green. */
@Suppress("MagicNumber")
internal class PhoneRulesTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! 23:59 · Later"

    @Test
    fun aRoadThatHandsThePhoneOnDoesNotGiveItBackFirst() {
        val (_, pack) =
            rig.played(
                """
                # PHONE: Ash, from 09:00
                @ Kit
                09:00 Kit: Look.
                ? Reply
                - [ok] Yes => Kit: "Good." {SEEN}
                - [ok] No => Kit: "Pity."
                % IF SEEN | yes
                # PHONE: Kit, from 09:05
                @ Ash
                09:06 Ash: Here.
                % END
                # PHONE: Nana, from 09:10
                @ Kit
                09:11 Kit: Rain.
                $end
                """,
            )
        assertEquals(listOf("kit", "nana"), pack.phones())
    }

    /** The note is read as the parser reads it, so spaces before it do not hide the phones of a title. */
    @Test
    fun aNoteBehindSpacesIsANote() {
        val (_, pack) = rig.played(PhoneRig.HOUR.replace("# PHONE", "  # PHONE"))
        assertEquals(listOf("kit", "ash"), pack.phones())
    }

    @Test
    fun tenHoursAreTheLastThatAreBack() {
        fun note(words: String) =
            "# PHONE: Ash, from 09:00\n@ Kit\n17:30 Kit: Look.\n# PHONE: Kit, from $words\n@ Ash\n$end"
        assertEquals(emptyList(), rig.errors(note("07:30, the same day again")))
        assertContains(rig.errors(note("07:30")).first().message, "the same day again")
        assertEquals(emptyList(), rig.errors(note("07:29")))
    }

    @Test
    fun afterAnAwayBlockItIsTheMinuteOfTheNote() {
        val (_, pack) =
            rig.played(
                "# PHONE: Ash, from 07:30\n# AWAY: 06:00 to 07:00\n@ Kit\n06:10 Kit: Look.\n# AWAY END\n* Rain falls.\n$end",
            )
        val rain = pack.ops.filterIsInstance<Op.Narrate>().single()
        assertEquals("07:30", rain.at?.clock.toString())
    }

    @Test
    fun aPageCannotBeFilledWhileThePhoneLiesAway() {
        val block = "@ Kit\n06:10 Kit: Look.\nK | It was [Kit].\n"
        val page = "# PHONE: Ash, from 07:30\n# AWAY: 06:00 to 07:00\n$block# AWAY END\n$end"
        assertContains(rig.errors(page).map { it.message }.toString(), "while the phone lies away")
    }

    /** The parser trims every line, so a note counts wherever it begins. */
    @Test
    fun indentedNotesAreNotes() {
        val script = "$MORNING# PHONE: Kit, from 09:05\n@ Ash\n09:06 Ash: Here.\n$end"
        val (title, _) = rig.played(script.lines().joinToString("\n") { "  $it" })
        assertEquals(listOf("ash-kit", "kit-ash"), title.cast.threads.map { it.id.value })
    }

    @Test
    fun aPhoneOnWhichNothingHappensIsNotHandedOver() {
        val twice =
            rig
                .errors(
                    "$MORNING# PHONE: Kit, from 09:05\n@ Ash\n# PHONE: Nana, from 09:06\n@ Kit\n09:07 Kit: Rain.\n$end",
                ).single()
        assertEquals(5, twice.ref?.line)
        assertContains(twice.message, "Nothing happens")
        val road = "% IF SEEN | yes\n09:02 Kit: Take it.\n# PHONE: Kit, from 09:05\n% END\n"
        assertEquals(
            10,
            rig
                .errors("$MORNING$REPLY$road@ Kit\n09:07 Kit: Rain.\n$end")
                .single()
                .ref
                ?.line,
        )
    }

    /** Two visits in a row, then a third phone: nobody sees the first one again in between. */
    @Test
    fun aPhoneIsNotGivenBackWhereNothingHappensOnIt() {
        fun visit(
            flag: String,
            who: String,
        ) = "% IF $flag | a visit\n# a remark\n# PHONE: $who, from 09:05\n@ Ash\n09:06 Ash: Here.\n% END\n# another\n"
        val visits = MORNING + REPLY + visit("SEEN", "Kit") + visit("-SEEN", "Nana")
        val next = "# PHONE: Nana, from 09:10\n@ Kit\n09:11 Kit: Rain.\n$end"
        assertEquals(listOf("kit", "nana", "nana"), rig.played(visits + next).second.phones())
        val back = "@ Kit\n09:11 Kit: Rain.\n$end"
        assertEquals(listOf("kit", "ash", "nana", "ash"), rig.played(visits + back).second.phones())
    }

    @Test
    fun anAwayBlockStandsUnderItsNoteAndAfterTheLastTurn() {
        val here = "$MORNING* 09:30 · Rain falls.\n# PHONE: Kit, from 09:31\n@ Ash\n09:32 Ash: Here.\n"
        val chat = "@ Kit\n09:35 Kit: Look.\n# AWAY END\n@ Kit\n09:41 Kit: Now.\n"

        fun again(
            block: String,
            above: String = "# a remark\n",
        ) = rig.errors(
            "$here# PHONE: Ash, from 09:40\n$above# AWAY: $block\n$chat$end",
        )
        assertEquals(emptyList(), again("09:30 to 09:40"))
        val early = again("09:29 to 09:40").single()
        assertEquals(ProblemCode.STORY_PHONE_CLOCK to 11, early.code to early.ref?.line)
        assertContains(early.message, "in the hand until 09:30")
        for (above in listOf("@ Nana\n", "@ Kit\n09:40 Kit: Hm.\n")) {
            assertContains(again("09:30 to 09:40", above).single().message, "right under its '# PHONE:' note")
        }
    }

    /** A visit cannot begin on a phone that lies away. */
    @Test
    fun noPhoneIsTakenUpInsideAnAwayBlock() {
        val visit = "% IF SEEN | yes\n# PHONE: Nana, from 09:10\n@ Ash\n09:11 Ash: Here.\n% END\n"
        val fault =
            rig.errors(
                "$MORNING$REPLY# PHONE: Kit, from 09:30\n# AWAY: 09:02 to 09:20\n" +
                    "@ Ash\n09:03 Ash: Look.\n$visit# AWAY END\n@ Ash\n09:31 Ash: Now.\n$end",
            )
        assertEquals(13, fault.first { "lies away" in it.message }.ref?.line)
    }

    private fun EpisodePack.phones() =
        ops
            .filterIsInstance<Op.Sys>()
            .filter { it.event.kind == StoryEvents.HANDOVER }
            .map { it.event.fields["phone"] }
}
