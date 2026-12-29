package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.model.ir.Op
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Whoever holds a phone is ME on it, in every line and under every name. */
@Suppress("MagicNumber")
internal class PhoneOwnerTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! 23:59 · Later"

    @Test
    fun theOwnerIsMeInWhatAnAnswerSays() {
        val (_, pack) =
            rig.played(
                """
                # PHONE: Ash, from 09:00
                @ Kit
                09:00 Kit: Look.
                ? Reply
                - [ok] Yes => Ash: "I do." · Kit: "Good." · Ash is typing…
                - [ok] No => You wait. Ash: "No." {NO}
                $end
                """,
            )
        val (yes, no) = pack.interactions.single().options
        assertEquals(listOf("self", "kit"), yes.outcome.filterIsInstance<Op.Say>().map { it.from.value })
        assertEquals(listOf("self"), no.outcome.filterIsInstance<Op.Say>().map { it.from.value })
        assertEquals(
            "You",
            yes.outcome
                .filterIsInstance<Op.Sys>()
                .single()
                .event.fields["me"],
        )
    }

    @Test
    fun theOwnerIsYouInWhatHappensToAGroup() {
        val (_, pack) =
            rig.played(
                """
                # PHONE: Ash, from 09:00
                @ GROUP · Crew
                * Ash created this group · Ash, Kit
                * Ash added Nana
                * Kit removed Ash
                * Ash is typing…
                09:01 Kit: Look.
                $end
                """,
            )
        assertEquals(
            listOf(
                mapOf("who" to "You", "members" to "You, Kit"),
                mapOf("actor" to "You", "target" to "Nana"),
                mapOf("actor" to "Kit", "target" to "You"),
                mapOf("me" to "You"),
            ),
            pack.ops.filterIsInstance<Op.Sys>().map { it.event.fields },
        )
    }

    /** What one's own phone never shows about its owner cannot be turned into a line about ME. */
    @Test
    fun aLineThatShowsTheOwnerAsSomebodyElseIsRefused() {
        for (line in listOf(
            "* Ash · online",
            "* Ash sent a photo · Gate",
            "* Missed voice call · Ash · 09.05",
            "! 09:05 · Ash: Up?",
        )) {
            val fault = rig.errors("$MORNING$line\n$end").single()
            assertEquals(ProblemCode.STORY_PHONE_UNSURE to 5, fault.code to fault.ref?.line, line)
            assertContains(fault.message, "ME")
        }
        val reply = "? Reply\n- [ok] Yes => Ash shared a ride with you: \"On the way\"\n- [ok] No => You wait."
        assertEquals(
            5,
            rig
                .errors("$MORNING$reply\n$end")
                .single()
                .ref
                ?.line,
        )
    }

    @Test
    fun aGuestSpeaksAsMe() {
        val phones = "[[phone]]\nid = \"red\"\nowner = \"ash\"\nguests = [\"nana\"]\n"
        val hour = "# PHONE: Nana, from 09:00\n# AWAY: 08:00 to 08:30\n@ GROUP · Crew\n08:01 Nana: Rain.\n# AWAY END\n"
        assertEquals(emptyList(), rig.errors("${hour}09:01 ME: It is Nana.\n$end", phones))
        val fault = rig.errors("${hour}09:01 Nana: It is Nana.\n$end", phones).single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE to 7, fault.code to fault.ref?.line)
        assertContains(fault.message, "Write ME")
    }

    @Test
    fun aPhoneCanBeNamedByItsIdAndBelongsToItsOwner() {
        val phones = "[[phone]]\nid = \"red\"\nowner = \"ash\"\n[[phone]]\nid = \"old\"\nowner = \"ash\"\n"
        val script = "$MORNING# PHONE: old, from 09:05\n@ Kit\n09:06 Ash: Here.\n$end"
        val (title, pack) = rig.played(script, phones)
        assertEquals(listOf("red-kit", "old-kit"), title.cast.threads.map { it.id.value })
        assertEquals("red", assertNotNull(PhoneTurns.TABLE.of(pack)).phone.value)
        val turn = pack.ops.filterIsInstance<Op.Sys>().single { it.event.kind == StoryEvents.HANDOVER }
        assertEquals(mapOf("phone" to "old", "holder" to "ash"), turn.event.fields)
        assertEquals(
            "self",
            pack.ops
                .filterIsInstance<Op.Say>()
                .last()
                .from.value,
        )
    }

    @Test
    fun meNeedsAContactBesideTheOwners() {
        val me = "{ id = 'ash', name = 'Ash', aliases = ['ME'], kind = 'ME' }"
        val cast = "contacts = [$me, { id = 'kit', name = 'Kit' }]\nthreads = []"
        val alone = "# PHONE: Ash, from 09:00\n@ Kit\n09:01 Ash: Look.\n"
        assertEquals(emptyList(), rig.errors(alone + end, cast = cast))
        val faults: List<Problem> =
            rig.errors(
                "$alone# PHONE: Kit, from 09:05\n@ Joe\n09:06 ME: Yes.\n$end",
                cast = cast,
            )
        val fault = faults.first { it.code == ProblemCode.BIND_PHONE_INVALID }
        assertEquals(2, fault.ref?.line)
        assertContains(fault.message, "contact beside ME")
    }
}
