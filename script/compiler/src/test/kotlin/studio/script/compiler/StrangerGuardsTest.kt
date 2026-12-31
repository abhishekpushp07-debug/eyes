package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.model.ir.Op
import kotlin.test.assertEquals

/** Rules of P52.09 to P52.11 that hold, and that could be broken without any other test of the phones. */
@Suppress("MagicNumber")
internal class StrangerGuardsTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! Later"

    private fun phone(
        id: String,
        more: String = "",
    ) = "[[phone]]\nid = '$id'\nowner = '$id'\n$more"

    /** A long list stands on lines of its own, and the wrong folder is on one of them. */
    @Test
    fun aWrongFolderIsToldAtItsOwnLine() {
        val phones = phone("ash", "folders = [\n  'bag',\n  'desk',\n]\n")
        val fault = rig.errors(MORNING + end, phones, papers = FOLDER).single()
        assertEquals(ProblemCode.BIND_PHONE_INVALID to 6, fault.code to fault.ref?.line)
    }

    /** One slip in files.toml is told once, there, and not again as a folder that is missing. */
    @Test
    fun aFaultInTheFilesIsNoFaultOfThePhones() {
        val phones = phone("ash", "folders = ['bag']\n")
        val told = rig.errors(MORNING + end, phones, papers = "colour = 'red'\n$FOLDER")
        assertEquals(setOf("files.toml"), told.map { it.ref?.file }.toSet(), told.joinToString("\n"))
    }

    /** The ground of a lock screen runs from one colour to another. Either one tells two phones apart. */
    @Test
    fun theSecondColourOfTheGroundTellsTwoPhonesApart() {
        fun alike(look: String) =
            rig
                .problems(PhoneRig.HOUR, phone("ash") + phone("kit", "[phone.profile]\n$look\n"))
                .count { it.code == ProblemCode.STORY_PHONE_UNSURE }
        assertEquals(1, alike("carrier = 'Net'"))
        assertEquals(0, alike("tokens = { surface3 = '#203040' }"))
    }

    /** She came by the link or stood in the first list. Both ways she reads along, and without them she does not. */
    @Test
    fun whoeverJoinedOrMadeAGroupIsInIt() {
        val cast =
            """
            contacts = [
                { id = 'self', name = 'ME', kind = 'ME' },
                { id = 'ash', name = 'Ash' },
                { id = 'kit', name = 'Kit' },
                { id = 'nana', name = 'Nana' },
            ]
            threads = [
                { id = 'crew', written = 'GROUP · Crew', title = 'Crew', kind = 'GROUP', host = 'chat', members = ['self', 'kit', 'nana'] },
            ]
            """

        fun told(event: String) =
            rig.errors("# PHONE: Ash, from 09:00\n@ GROUP · Crew\n${event}09:06 Kit: Hello.\n$end", cast = cast)
        assertEquals(listOf(ProblemCode.STORY_PHONE_UNSURE), told("").map { it.code })
        assertEquals(emptyList(), told("* Ash joined using this group's invite link\n"))
        assertEquals(emptyList(), told("* Kit created this group · Ash, Kit\n"))
    }

    /** A lock line above the first note rings on a phone that nobody holds yet. */
    @Test
    fun aLockLineAsksWhosePhoneItIsToo() {
        val fault = rig.errors("! 08:59 · Kit: Up?\n$MORNING$end").single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE to 2, fault.code to fault.ref?.line)
    }

    /** Nana has no phone in the file. That is one fault at her note, and no word of an IF that is not there. */
    @Test
    fun aNoteWithoutItsPhoneIsToldOnce() {
        val told = rig.errors("# PHONE: Nana, from 09:00\n@ Kit\n09:01 Kit: Look.\n$end", phone("ash"))
        assertEquals(listOf(ProblemCode.BIND_PHONE_INVALID to 2), told.map { it.code to it.ref?.line })
    }

    /** Late in the evening he reads what came in the night before, from ten until one. */
    @Test
    fun aNightBeforeBeginsOnTheDayBeforeItsEnd() {
        val night = "# AWAY: 22:00 to 01:00\n@ Ash\n22:10 Ash: Up?\n00:20 Ash: Asleep?\n# AWAY END\n"
        val script = "$MORNING# PHONE: Kit, from 23:30, later the same day\n$night@ Ash\n23:31 Ash: Now.\n$end"
        val said =
            rig
                .played(script)
                .second.ops
                .filterIsInstance<Op.Say>()
                .map { "${it.at?.date} ${it.at?.clock}" }
        assertEquals(listOf("1 Jan 2030 09:01", "31 Dec 2029 22:10", "1 Jan 2030 00:20", "1 Jan 2030 23:31"), said)
    }

    private companion object {
        const val FOLDER = "[[folder]]\nid = \"bag\"\nname = \"Bag\"\n"
    }
}
