package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** P52.10: the owner becomes You on the own phone, and nobody else does. */
@Suppress("MagicNumber")
internal class PhoneCutAttackTest {
    @get:Rule
    val rig = PhoneRig()

    private fun cast(
        owner: String,
        other: String,
        group: String = "Home",
    ) = """
        contacts = [
            { id = 'self', name = 'ME', kind = 'ME' },
            { id = 'one', name = '$owner' },
            { id = 'two', name = '$other' },
        ]
        threads = [{ id = 'home', written = 'GROUP · $group', title = '$group', kind = 'GROUP', host = 'chat', members = ['one', 'two'] }]
        """

    /** Didi and Meena Didi: "Meena You is typing" is no name of anybody. */
    @Test
    fun aNameThatEndsLikeTheOwnersStaysWhole() {
        val (_, pack) =
            rig.played(
                "# PHONE: Didi, from 09:00\n@ Meena Didi\n09:01 Meena Didi: Look.\n* Meena Didi is typing…\n" +
                    "? Reply\n- [ok] Yes => Meena Didi: \"Good.\"\n- [ok] No => Didi: \"No.\"\n! Later",
                cast = cast("Didi", "Meena Didi"),
            )
        val typing = pack.ops.filterIsInstance<Op.Sys>().map { it.event.fields }
        assertEquals(listOf(mapOf("who" to "Meena Didi")), typing, pack.ops.toString())
        val said =
            pack.interactions
                .single()
                .options
                .map { it.outcome.filterIsInstance<Op.Say>().map { say -> say.from.value } }
        assertEquals(listOf(listOf("two"), listOf("self")), said)
    }

    /** Kamal and Kamla differ by one vowel sign, which is no letter for a pattern that asks for letters. */
    @Test
    fun aNameWithOneVowelSignMoreStaysWhole() {
        val kamal = "\u0915\u092e\u0932"
        val kamla = "$kamal\u093e"
        val (_, pack) =
            rig.played(
                "# PHONE: $kamal, from 09:00\n@ GROUP · Home\n* $kamal removed $kamla\n* $kamal added $kamla\n" +
                    "09:01 $kamla: Hi.\n! Later",
                cast = cast(kamal, kamla),
            )
        val row = mapOf("actor" to "You", "target" to kamla)
        assertEquals(listOf(row, row), pack.ops.filterIsInstance<Op.Sys>().map { it.event.fields })
    }

    /** Between quotes stand the words of the story. */
    @Test
    fun whatSomebodyQuotesStaysAsWritten() {
        val words = "She wrote 'Ash is typing…' all day"
        val (_, pack) =
            rig.played(
                PhoneRig.MORNING + "? Reply\n- [ok] Yes => Kit: \"$words\"\n- [ok] No => Kit: \"No.\"\n! Later",
            )
        val said =
            pack.interactions
                .single()
                .options
                .first()
                .outcome
                .filterIsInstance<Op.Say>()
                .single()
        assertEquals(words, (said.body as Body.Text).text)
    }

    /** Most writing tools bend the quotes, and every other name may speak in them. */
    @Test
    fun theOwnerSpeaksInBentQuotesToo() {
        val (_, pack) =
            rig.played(
                PhoneRig.MORNING + "? Reply\n- [ok] Yes => Ash: “Good.”\n- [ok] No => Kit: “No.”\n! Later",
            )
        val said =
            pack.interactions
                .single()
                .options
                .map { it.outcome.filterIsInstance<Op.Say>().map { say -> say.from.value } }
        assertEquals(listOf(listOf("self"), listOf("kit")), said, "His own reply is read out as a line of the story")
    }

    /** The words between bent quotes are the words of the story as well. */
    @Test
    fun whatStandsBetweenBentQuotesStaysAsWritten() {
        val words = "She wrote. Ash is typing… all day"
        val (_, pack) =
            rig.played(PhoneRig.MORNING + "? Reply\n- [ok] Yes => Kit: “$words”\n- [ok] No => Kit: “No.”\n! Later")
        val said =
            pack.interactions
                .single()
                .options
                .first()
                .outcome
                .filterIsInstance<Op.Say>()
                .single()
        assertEquals(words, (said.body as Body.Text).text)
    }

    /** The player holds the phone for her, so nobody on it can see her type. */
    @Test
    fun aGuestIsNotSeenTyping() {
        val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\nguests = [\"nana\"]\n"
        val script = PhoneRig.MORNING.replace("PHONE: Ash", "PHONE: Nana") + "* Nana is typing…\n! Later"
        val typing =
            Emitter.prepare(rig.source(script, ash), CompileOptions()).let { title ->
                val told = title.compilation.problems.filter { it.severity == Severity.ERROR }
                told.map { it.ref?.line } to
                    PackCodec.V1.decode(title.files["s1/e01.pack"] ?: byteArrayOf()).getOrNull()
            }
        val shown =
            typing.second
                ?.ops
                .orEmpty()
                .filterIsInstance<Op.Sys>()
                .map { it.event.fields }
        assertFalse(mapOf("who" to "Nana") in shown, "The chat says 'Nana is typing…' to Nana herself")
    }
}
