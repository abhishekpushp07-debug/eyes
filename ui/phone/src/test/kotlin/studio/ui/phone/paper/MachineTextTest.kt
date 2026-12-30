package studio.ui.phone.paper

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.BaselineShift
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.model.Words
import studio.script.model.story.PaperBar
import studio.script.model.story.PaperSize
import studio.script.model.story.TypeHabits

@Suppress("MagicNumber") // Synthetic lines.
internal class MachineTextTest {
    private val line = "The gate. A clerk, 3.45 paid. Even so."

    @Test
    fun onlyTheDeclaredLetterCarriesTheHabit() {
        val machine = MachineText(TypeHabits(sinks = "e", worn = "a"))
        val printed = machine.print(line, Color.Black)
        val sunk = printed.spanStyles.filter { it.item.baselineShift != null }
        val pale = printed.spanStyles.filter { it.item.color != Color.Unspecified }
        assertEquals(listOf("e"), sunk.map { line.substring(it.start, it.end) }.distinct())
        assertEquals(listOf("a"), pale.map { line.substring(it.start, it.end) }.distinct())
        assertEquals(setOf(BaselineShift(-1f / 12)), sunk.map { it.item.baselineShift }.toSet())
        assertEquals(setOf(Color.Black.copy(alpha = 0.55f)), pale.map { it.item.color }.toSet())
        assertEquals(line.count { it == 'e' }, sunk.size)
        assertEquals(line.count { it == 'a' }, pale.size)
        assertEquals(sunk.map { TextRange(it.start, it.end) }, machine.places(TypeHabits.SINKS, line))
    }

    @Test
    fun theRoomAfterAFullStopIsWiderAndNoLetterIsAdded() {
        val machine = MachineText(TypeHabits(afterStop = 2))
        val printed = machine.print(line, Color.Black)
        assertEquals(line, printed.text)
        val wide = printed.spanStyles.map { it.start }
        assertEquals(listOf(line.indexOf(" A clerk"), line.indexOf(" Even")), wide)
        assertTrue(machine.places(TypeHabits.AFTER_STOP, "12. The gate").isEmpty())
    }

    @Test
    fun aVowelSignIsNeverPartedFromItsLetter() {
        val hindi = "पिता की चाबी दफ़्तर में है। मीनू पीछे क्षमा माँगती है।"
        val habits = TypeHabits(sinks = "प", worn = "क", afterStop = 2)

        fun shown(trait: String) = MachineText(habits).places(trait, hindi).map { hindi.substring(it.min, it.max) }
        assertEquals(listOf("पि", "पी"), shown(TypeHabits.SINKS))
        assertEquals(listOf("की", "क्ष"), shown(TypeHabits.WORN))
        assertEquals(listOf(" "), shown(TypeHabits.AFTER_STOP))

        val page = TypedPaper(persistentListOf(hindi, "दूसरी लाइन यहाँ है।"), PaperSize(), habits)
        assertEquals("पिता", page.cut(TypeHabits.SINKS))
        assertEquals("है। मीनू", page.cut(TypeHabits.AFTER_STOP))
        assertEquals("पिता की चाबी दफ़्तर में \nदूसरी लाइन यहाँ है।", page.cut(TypeHabits.LEADING))
    }

    @Test
    fun aPageWithoutHabitsIsDrawnAsItWas() {
        for (machine in listOf(MachineText(), MachineText(TypeHabits()))) {
            val printed = machine.print(line, Color.Black)
            assertEquals(line, printed.text)
            assertTrue(printed.spanStyles.isEmpty())
            assertNull(machine.count(1))
        }
    }

    @Test
    fun aBarIsInkOverNoLetterAtAll() {
        val covered = "Paid to ${PaperBar.BLOCK.toString().repeat(6)} at noon"
        val printed = MachineText().print(covered, Color.Black).text
        assertEquals(covered.length, printed.length)
        assertEquals("Paid to ", printed.substringBefore('\u00a0'))
        assertTrue(PaperBar.BLOCK !in printed)
    }

    @Test
    fun aPageIsSpokenInOnePieceWithItsTitleFirst() {
        val lines =
            persistentListOf("Paid to ${PaperBar.BLOCK.toString().repeat(4)} at noon.", " ", "The gate is shut.")
        val page = TypedPaper(lines, PaperSize(), TypeHabits(numbers = "(1)"))
        assertEquals(
            "Slip. (1) Paid to (Covered, letters: 4) at noon.\n(2) The gate is shut.",
            page.spoken("Slip", Words.of("en")),
        )
    }

    @Test
    fun paragraphsAreCountedInTheMachinesOwnWay() {
        val ways = listOf("1.", "1)", "(1)").map { MachineText(TypeHabits(numbers = it)).count(12) }
        assertEquals(listOf("12.", "12)", "(12)"), ways)
    }

    @Test
    fun aLetterThatOnlyTheOtherMachineSpoilsIsHeldUpHereToo() {
        fun page(habits: TypeHabits) = TypedPaper(persistentListOf("The clerk at the gate"), PaperSize(), habits)
        val sinks = page(TypeHabits(sinks = "e"))
        val plain = page(TypeHabits())
        assertNull(plain.cut(TypeHabits.SINKS))
        assertEquals(sinks.cut(TypeHabits.SINKS), plain.beside(sinks).cut(TypeHabits.SINKS))
        assertEquals("e", sinks.beside(page(TypeHabits(sinks = "a"))).sought.sinks)
    }
}
