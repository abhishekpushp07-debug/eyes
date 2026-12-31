package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import studio.script.compiler.emit.Emitter
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.StoryEvents
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P52.09 and P52.10: what somebody types who has only read the rules. Every one of these was found red. */
@Suppress("MagicNumber")
internal class StrangerPhonesTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! Later"
    private val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n"

    private fun file(phones: String): List<Problem> =
        rig.errors(MORNING + end, phones).filter { it.ref?.file == "book/phones.toml" }

    /** He writes the battery under the owner. "Did you mean 'folders'?" sends him to a list of papers. */
    @Test
    fun aKeyOfTheLookIsSentToTheTableOfTheLook() {
        for (line in listOf(
            "battery = 64",
            "wallpaper = \"sea\"",
            "carrier = \"Net\"",
            "dark = true",
            "case = \"#B8683C\"",
        )) {
            val fault = file("$ash$line\n").first()
            assertEquals(4, fault.ref?.line, line)
            assertFalse("folders" in fault.message, "$line: ${fault.message}")
            assertContains(fault.message, "[phone.profile]", message = line)
        }
    }

    /** "Expected a list" at a line in which he sees no list. */
    @Test
    fun aBracketTooFewIsShownWithBoth() {
        assertContains(file("[phone]\nid = \"ash\"\nowner = \"ash\"\n").first().message, "[[phone]]")
        assertContains(file("${ash}guests = \"nana\"\n").first().message, "[\"nana\"]")
    }

    /** Whoever does what the refusal says has the phone, the hand and the hour that he wrote, or reads where the comma goes. */
    @Test
    fun aMissingCommaIsNotAWrongName() {
        val asked = Regex("called '(.*)'\\. Did you mean '(.*)'\\?")
        for ((note, meant) in listOf(
            "Kit from 09:20" to "kit, kit, 09:20",
            "Kit; from 09:20" to "kit, kit, 09:20",
            "Kit held by Ash, from 09:20" to "kit, ash, 09:20",
            "Kit (held by Ash), from 09:20" to "kit, ash, 09:20",
            "Kit, held by Ash from 09:20" to "kit, ash, 09:20",
        )) {
            val script = "$MORNING# PHONE: $note\n@ Nana\n09:21 Nana: Here.\n$end"
            val said = rig.errors(script).first().message
            val (typed, other) = asked.find(said)?.destructured ?: continue
            assertEquals(
                meant,
                rig
                    .played(script.replace(typed, other))
                    .second
                    .hands()
                    .last(),
                said,
            )
        }
    }

    /** A phone is named by its id as well, and "Did you mean 'ME'?" is an answer to nothing. */
    @Test
    fun theIdOfAPhoneIsOfferedToWhoeverMistypesIt() {
        val two = "$ash[[phone]]\nid = \"then\"\nowner = \"ash\"\n"
        for (typed in listOf("Then", "thne", "THEN")) {
            val fault = rig.errors("$MORNING# PHONE: $typed, from 09:10\n@ Kit\n09:11 Kit: Hm.\n$end", two).first()
            assertEquals(5, fault.ref?.line)
            assertContains(fault.message, "'then'", message = typed)
        }
    }

    /** Both roads have a phone, and where they meet nobody holds one: Kit writes into a chat that lies on no phone. */
    @Test
    fun aLineWithoutAPhoneIsToldBehindAnIfToo() {
        fun visit(
            road: String,
            who: String,
            other: String,
        ) = "% IF $road | road\n# PHONE: $who, from 09:00\n@ $other\n09:01 $other: Look.\n% END\n"
        val one = visit("SEEN", "Ash", "Kit")
        val both = one + visit("-SEEN", "Kit", "Ash")
        for ((roads, line) in listOf(one to 7, both to 12)) {
            val second = "= EP 2 | Two | 2 Jan 2030 | Again.\n$roads@ Nana\n09:05 Nana: And now?\n09:06 ME: Yes.\n$end"
            val problems =
                Emitter
                    .prepare(
                        rig.chapters("$MORNING$REPLY$end", second),
                        CompileOptions(),
                    ).compilation.problems
            val told = problems.filter { it.severity == Severity.ERROR }.map { it.code to it.ref?.line }
            assertContains(told, ProblemCode.STORY_PHONE_UNSURE to line, roads)
        }
    }

    /** Ashu is Ash. On Kit's phone she would stand in the list twice, each time with half of what she wrote. */
    @Test
    fun onePersonIsOneChatByWhicheverName() {
        val cast =
            """
            contacts = [
                { id = 'self', name = 'ME', kind = 'ME' },
                { id = 'ash', name = 'Ash', aliases = ['Ashu'] },
                { id = 'kit', name = 'Kit' },
            ]
            threads = []
            """
        val script = "# PHONE: Kit, from 09:00\n@ Ash\n09:01 Ash: Look.\n@ Ashu\n09:02 Ash: Here.\n$end"
        val problems = rig.problems(script, cast = cast)
        val told = problems.any { it.ref?.line == 5 && "Ash" in it.message }
        val chats =
            rig
                .played(script, cast = cast)
                .first.cast.threads
                .map { it.id.value }
        assertTrue(told || chats.size == 1, "$chats, and not a word: ${problems.map { it.message }}")
    }

    /** A keyboard makes three dots, a word processor makes one sign of them. */
    @Test
    fun threeDotsAreTheSignOfTypingToo() {
        for (who in listOf("Ash", "Kit")) {
            val script = "$MORNING* $who is typing...\n$end"
            val told = rig.problems(script).any { it.ref?.line == 5 }
            val shown =
                rig
                    .played(script)
                    .second.ops
                    .filterIsInstance<Op.Narrate>()
                    .flatMap { it.beats }
            assertTrue(told || shown.isEmpty(), "On her own phone the player reads $shown, and the writer nothing")
        }
    }

    /** Phone, hand and hour of every change. */
    private fun EpisodePack.hands(): List<String> =
        ops.filterIsInstance<Op.Sys>().filter { it.event.kind == StoryEvents.HANDOVER }.map {
            "${it.event.fields["phone"]}, ${it.event.fields["holder"]}, ${it.at?.clock}"
        }
}
