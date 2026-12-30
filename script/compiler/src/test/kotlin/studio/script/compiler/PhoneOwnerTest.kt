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

    /** What a guest does in this minute he does on this phone, alone with one person or in a group. The rest is story. */
    @Test
    fun aGuestIsSeenOnlyInWhatOthersDidOrWhatIsLongAgo() {
        val phones = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\nguests = [\"nana\"]\n"
        for (chat in listOf("Kit", "GROUP · Crew")) {
            fun line(words: String) =
                rig
                    .errors("# PHONE: Nana, from 09:00\n@ $chat\n09:01 Kit: Look.\n$words\n$end", phones)
                    .map { it.code to it.ref?.line }
            for (now in listOf(
                "09:02 Nana: Here.",
                "* Nana is typing…",
                "* Nana · online",
                "* Nana sent a photo · Gate",
                "* Nana sent you a private message",
                "* Nana shared a ride with you: \"On the way\"",
                "! 09:05 · Nana: Up?",
                "? Reply\n- [ok] Yes => Nana is typing…\n- [ok] No => You wait.",
                "? Reply\n- [ok] Yes => You wait. Nana: “Good.”\n- [ok] No => You wait.",
            )) {
                assertEquals(listOf(ProblemCode.STORY_PHONE_UNSURE to 5), line(now), "$chat: $now")
            }
            for (told in listOf(
                "* Nana · last seen 08:00",
                "* Kit removed Nana",
                "* Incoming voice call · Nana",
                "* Kit is typing…",
                "* Nana: \"What is this?\"",
                "01 May 2029 Nana: Old.",
                "09:02 ME: Here.",
            )) {
                assertEquals(emptyList(), line(told), "$chat: $told")
            }
        }
    }

    /** Somebody with a phone of his own takes another one: the phone and its chats stay those of the owner. */
    @Test
    fun aPhoneIsHeldBySomebodyElse() {
        val seized = "$MORNING# PHONE: Kit, held by Ash, from 09:10\n@ Nana\n09:11 ME: Who is this?\n$end"
        val (title, pack) = rig.played(seized)
        assertEquals(listOf("ash-kit", "kit-nana"), title.cast.threads.map { it.id.value })
        val turn = pack.ops.filterIsInstance<Op.Sys>().single { it.event.kind == StoryEvents.HANDOVER }
        assertEquals(mapOf("phone" to "kit", "holder" to "ash"), turn.event.fields)

        fun fault(note: String) =
            rig.errors(seized.replace("Kit, held by Ash", note)).first().let {
                it.message to
                    it.ref?.line
            }
        val line = 5
        assertEquals("Nobody in the cast is called 'Ahs'. Did you mean 'Ash'?" to line, fault("Kit, held by Ahs"))
        assertContains(fault("Kit, held by ").first, "Write it as")
        assertContains(fault("Kit, held by ME").first, "ME is whoever holds the phone")
        val late = seized.replace("Kit, held by Ash, from 09:10", "Kit, from 09:10, held by Ash")
        assertContains(rig.errors(late).first().message, "held by")
        assertEquals(listOf(7), rig.errors(seized.replace("ME: Who", "Ash: Who")).map { it.ref?.line })
    }

    /** A guest has no phone of his own, so his name can mean only one. */
    @Test
    fun aGuestIsOnOnePhone() {
        val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\nguests = [\"nana\"]\n"
        val kit = "[[phone]]\nid = \"kit\"\nowner = \"kit\"\nguests = [\"joe\", \"%s\"]\n"

        fun faults(guest: String) =
            rig.errors(MORNING + end, ash + kit.format(guest), cast = FIVE).map {
                it.message to
                    it.ref?.line
            }
        assertEquals(emptyList(), faults("ann"))
        val (owner, line) = faults("ash").single()
        assertEquals(8, line)
        assertContains(owner, "'# PHONE: kit, held by ash'")
        assertContains(faults("nana").single().first, "'# PHONE: kit, held by nana'")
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

    private companion object {
        val FIVE =
            """
            contacts = [
                { id = 'self', name = 'ME', kind = 'ME' },
                { id = 'ash', name = 'Ash' },
                { id = 'kit', name = 'Kit' },
                { id = 'nana', name = 'Nana' },
                { id = 'joe', name = 'Joe' },
                { id = 'ann', name = 'Ann' },
            ]
            threads = []
            """
    }
}
