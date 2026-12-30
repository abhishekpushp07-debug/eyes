package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P52.09: what a writer types into phones.toml by mistake. Red until the pocket is mended. */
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

    /** cast.toml refuses two people with one name, because a line of the script then means the wrong one. */
    @Test
    fun aSavedNameIsNotTheNameOfSomebodyElse() {
        assertEquals(listOf<Int?>(4), faults("${ash}names = { kit = \"Nana\" }\n").map { it.ref?.line })
    }
}
