package studio.script.compiler.text

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class SecondReaderTest {
    private val lines = List(LINES) { TwinLine("k$it", "Kal subah $it baje aana.", "Come at $it tomorrow morning.") }
    private val all = lines.mapNotNull { SecondReader.read(it, "rk") }

    @Test
    fun aChangedWordOpensItsOwnLineAndNoOther() {
        val read = SecondReader("tm", all)
        assertEquals(List(lines.size) { ReadState.READ }, lines.map(read::state))
        val target = lines.first().copy(target = "Come at 0 tomorrow.")
        val source = lines.first().copy(source = "Kal shaam 0 baje aana.")
        assertEquals(listOf(ReadState.CHANGED, ReadState.CHANGED), listOf(target, source).map(read::state))
        assertEquals(ReadState.OPEN, read.state(TwinLine("new", "Haan", "Yes")))
        val again = SecondReader("tm", all + listOfNotNull(SecondReader.read(target, "sv")))
        assertEquals(listOf(ReadState.READ, ReadState.READ), listOf(target, lines.first()).map(again::state))
    }

    @Test
    fun theTranslatorIsNoSecondReader() {
        assertEquals(ReadState.OPEN, SecondReader("rk", all).state(lines.first()))
        assertNull(SecondReader.read(lines.first(), "Reader"))
    }

    @Test
    fun theFileIsSortedAndABrokenLineIsNoYes() {
        val text = SecondReader.write(all.reversed() + all)
        assertEquals(all, SecondReader.parse(text))
        assertEquals(text, SecondReader.write(SecondReader.parse(text.replace("\n", "\r\n"))))
        assertEquals(emptyList(), SecondReader.parse("k0\tabc\nk1\tabc\tA Reader\n<<<<<<<\n"))
    }

    private companion object {
        const val LINES = 5
    }
}
