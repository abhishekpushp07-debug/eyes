package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.model.ir.Op
import kotlin.test.assertEquals

/** What a rule that was made stricter must leave alone: words and names that were right all along. */
@Suppress("MagicNumber")
internal class StrangerHarmTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! Later"

    /** "Kit (cousin)" is a name of the cast, though "Kit" is one too. */
    @Test
    fun aNameThatBeginsWithAnotherNameIsTakenAsItIs() {
        for (name in listOf("Kit (cousin)", "Kit Kumar")) {
            val cast = people("{ id = 'kit2', name = '$name' }")
            val script = "$MORNING# PHONE: $name, from 09:20\n@ Ash\n09:21 Ash: Look.\n$end"
            assertEquals(emptyList(), rig.errors(script, cast = cast).map { it.message }, name)
        }
    }

    /** The night of the first of January goes on behind twelve, and nobody has to say "later" for that. */
    @Test
    fun theSameNightGoesOnBehindMidnight() {
        for (words in listOf("later the same night", "the same night", "that night", "usi raat")) {
            assertEquals(listOf("2 Jan 2030 00:21"), after("23:50", "from 00:20, $words", "00:21"), words)
        }
    }

    /** An hour that lies later is on the same day in any case, and a remark on the place is no date. */
    @Test
    fun wordsThatChangeNothingAreNotRefused() {
        val idle = listOf("today", "the same day", "that evening", "aaj", "in the next room", "doosre kamre mein")
        for (words in idle) {
            assertEquals(listOf("1 Jan 2030 18:06"), after("17:30", "from 18:05, $words", "18:06"), words)
        }
    }

    /** She has an old number. cast.toml gives it a chat of its own, and what is written to one is not read in the other. */
    @Test
    fun twoChatsWithOnePersonStayTwoWhereTheCastSaysSo() {
        val old =
            "{ id = 'old', written = 'Ash (old)', title = 'Ash', kind = 'CHAT', host = 'chat', " +
                "members = ['self', 'ash'] }"
        val lines = listOf("@ Ash\n09:01 Ash: New.\n", "@ Ash (old)\n09:01 Ash: Old.\n")
        for (order in listOf(lines, lines.reversed())) {
            val script = "# PHONE: Kit, from 09:00\n${order.joinToString("")}$end"
            val chats =
                rig
                    .played(script, cast = people(threads = old))
                    .first.cast.threads
                    .map { it.id.value }
            assertEquals(setOf("kit-ash", "kit-old"), chats.toSet(), script)
        }
    }

    private fun people(
        more: String = "",
        threads: String = "",
    ) = "contacts = [\n{ id = 'self', name = 'ME', kind = 'ME' },\n{ id = 'ash', name = 'Ash' },\n" +
        "{ id = 'kit', name = 'Kit' },\n$more\n]\nthreads = [\n$threads\n]"

    /** What Kit reads on his phone after a last line on that of Ash, or what the writer is told. */
    private fun after(
        last: String,
        note: String,
        then: String,
    ): List<String> {
        val first = "# PHONE: Ash, from 09:00\n@ Kit\n$last Kit: Look.\n"
        val script = "$first# PHONE: Kit, $note\n@ Ash\n$then Ash: Hm.\n$end"
        val told = rig.errors(script).map { it.message }
        return told.ifEmpty { times(script).takeLast(1) }
    }

    private fun times(script: String): List<String> =
        rig
            .played(script)
            .second.ops
            .filterIsInstance<Op.Say>()
            .map { "${it.at?.date} ${it.at?.clock}" }
}
