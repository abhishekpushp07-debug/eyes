package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P52.09: what a writer types into phones.toml by mistake. */
@Suppress("MagicNumber")
internal class PhoneFileAttackTest {
    @get:Rule
    val rig = PhoneRig()

    private val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n"

    private fun faults(phones: String): List<Problem> =
        rig.errors(PhoneRig.MORNING + "! Later", phones).filter { it.ref?.file == "book/phones.toml" }

    /** A writer does not know what a PhoneId is, nor that small Latin letters are asked for. */
    @Test
    fun anIdThatIsNoWordIsAnsweredInWords() {
        for (id in listOf("Ash", "\u0906\u0936\u093e", "ash old", "")) {
            val fault = faults("[[phone]]\nid = \"$id\"\nowner = \"ash\"\n").single()
            assertEquals(2, fault.ref?.line)
            assertFalse("PhoneId" in fault.message, "'$id': ${fault.message}")
        }
    }

    @Test
    fun aHyphenIsToldAtThePhoneThatHasIt() {
        val fault = faults("$ash[[phone]]\nid = \"kit-old\"\nowner = \"kit\"\n").single()
        assertTrue(fault.ref?.line in 4..5, "line ${fault.ref?.line}: ${fault.message}")
    }

    /** The chat would stand in the list without a name, and a screen reader would say nothing for it. */
    @Test
    fun aSavedNameIsNeverBlank() {
        for (name in listOf("", "   ")) {
            assertEquals(listOf<Int?>(4), faults("${ash}names = { kit = \"$name\" }\n").map { it.ref?.line }, "'$name'")
        }
    }

    /** Whoever hides Kit under Nana's name does what any phone allows. The script calls both as cast.toml does. */
    @Test
    fun somebodyMayBeHiddenUnderAnotherName() {
        assertEquals(emptyList(), faults("${ash}names = { kit = \"Nana\" }\n"))
    }

    /** The first answer to "Ash" offers hyphens, and the second one refuses them: he corrects the same line twice. */
    @Test
    fun aWrongIdIsNotAnsweredWithAnotherWrongForm() {
        val fault = faults("[[phone]]\nid = \"Ash\"\nowner = \"ash\"\n").single()
        assertFalse("hyphen" in fault.message || "gate-cam" in fault.message, fault.message)
    }
}
