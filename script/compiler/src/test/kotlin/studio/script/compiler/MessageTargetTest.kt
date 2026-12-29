package studio.script.compiler

import org.junit.Rule
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.ir.words
import kotlin.test.Test
import kotlin.test.assertEquals

/** An answer that is a message carries it as the phone shows it, sign by sign, so that no other one passes for it. */
internal class MessageTargetTest {
    @get:Rule
    val rig = PhoneRig()

    private val script =
        """
        @ Kit
        09:01 Kit: मेरे पिता, ₹500!
        09:02 Kit: [voice note, 0.10]
        09:02 Kit: "He left at nine."
        09:03 Kit: [voice note, 0.10]
        09:03 Kit: "Nobody left."
        09:04 Kit: [2 photos] The gate
        09:05 Kit: [forwarded: Read this. Now.] Read this.
        ? Which one?
        - [ok] This => Kit: "Yes."
        ! 09:30 · Kit: Later
        """

    @Test
    fun itSaysWhatTheBubbleSays() {
        val starts = listOf("09:01, \"मेरे", "09:02, \"[voice", "09:03, \"[voice", "09:04, \"[2", "09:05, \"[forwarded")
        val bind =
            """
            [[choice]]
            at = "Which one?"
            present = "tool"
            tool = "search"
            [[choice.option]]
            at = "This"
            targets = [${starts.joinToString { "'message(kit, $it\")'" }}]
            """
        val (_, pack) = rig.played(script, bind = bind)
        val wanted = listOf("मेरे पिता, ₹500!", "He left at nine.", "Nobody left.", "The gate", "Read this.")
        val told = pack.interactions.flatMap { it.options }.flatMap { it.targets }
        val bubbles = pack.ops.filterIsInstance<Op.Say>().map { it.body.words() }
        assertEquals(wanted.map { words -> Target.Message(KIT, bubbles.last { words in it }) }, told)
    }

    private companion object {
        val KIT = ThreadId("kit")
    }
}
