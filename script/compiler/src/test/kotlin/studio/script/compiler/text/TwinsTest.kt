package studio.script.compiler.text

import org.junit.Test
import kotlin.test.assertEquals

internal class TwinsTest {
    private val glossary = Glossary(mapOf("Porter" to "पोर्टर", "Desk" to "डेस्क"), setOf("PDF", "Block C"))
    private val good =
        listOf(
            TwinLine("a", "Porter ne 21.15 pe darwaza khola tha.", "पोर्टर ने 21.15 पर दरवाज़ा खोला था।"),
            TwinLine(
                "b",
                "Kisne kaha: “Porter ne 21.15 pe darwaza khola tha”?",
                "किसने कहा: “पोर्टर ने 21.15 पर दरवाज़ा खोला था”?",
            ),
            TwinLine("c", "Yeh PDF dekho, Block C ka hai 😶", "यह PDF देखो, Block C का है 😶"),
            TwinLine("d", "{count} log, Rs 4,500 har ek ka", "{count} लोग, हर एक के Rs 4,500"),
            TwinLine("e", "", ""),
            TwinLine("f", "PDF", "PDF"),
            TwinLine("g", "Ok 👍", "ठीक 👍"),
            TwinLine("h", "Rs 400 do", "Rs 400 दो"),
            TwinLine("i", "Rs 400", "Rs 400"),
            TwinLine("j", "5 km", "5 km"),
        )

    @Test
    fun aGoodTableRaisesNothing() {
        assertEquals(emptyList(), Twins(good, glossary, "hi").faults())
        val english =
            listOf(
                TwinLine("a", "Porter ne 21.15 pe darwaza khola tha.", "Porter opened the door at 21.15."),
                TwinLine("c", "Yeh PDF dekho, Block C ka hai 😶", "Look at this PDF, it is from Block C 😶"),
            )
        assertEquals(emptyList(), Twins(english, Glossary(mapOf("Porter" to "Porter"), glossary.fixed), "en").faults())
        assertEquals(
            listOf(TwinRule.SCRIPT),
            Twins(listOf(TwinLine("h", "do", "दो")), Glossary(), "en").faults().map {
                it.rule
            },
        )
    }

    @Test
    fun twelvePlantedFaultsGiveTwelveFinds() {
        find("a", " ", TwinRule.MISSING)
        find("a", "Porter ne 21.15 pe darwaza khola tha.", TwinRule.COPIED, TwinRule.NAME)
        find("a", "पोर्टर opened the old door at 21.15", TwinRule.SCRIPT)
        find("a", "पोर्टर ने 21.51 पर दरवाज़ा खोला था।", TwinRule.NUMBER)
        find("a", "पोर्टर ने रात को दरवाज़ा खोला था।", TwinRule.NUMBER)
        find("a", "पोर्टर ने २१.१५ पर दरवाज़ा खोला था।", TwinRule.DIGITS, TwinRule.DIGITS)
        find("a", "कुली ने 21.15 पर दरवाज़ा खोला था।", TwinRule.NAME)
        find("b", "किसने कहा: “दरवाज़ा पोर्टर ने 21.15 पर खोला था”?", TwinRule.QUOTE)
        find("c", "यह काग़ज़ देखो, Block C का है 😶", TwinRule.FIXED)
        find("c", "यह PDF देखो, Block C का है", TwinRule.SIGN)
        find("d", "लोग, हर एक के Rs 4,500", TwinRule.SLOT)
        find("d", "{names} लोग, हर एक के Rs 45,00", TwinRule.SLOT, TwinRule.NUMBER)
    }

    @Test
    fun aFaultSaysWhereItStandsAndWhatIsWrong() {
        val line = TwinLine("a", "Rs 40 do", "Rs 400 दो", "message 7")
        val fault = Twins(listOf(line), Glossary(), "hi").faults().single()
        assertEquals("message 7 · a · does not carry the same numbers, times and sums · [40] became [400]", "$fault")
    }

    private fun find(
        key: String,
        target: String,
        vararg rules: TwinRule,
    ) {
        val others = if (key == "a") good.filterNot { it.key == "b" } else good
        val table = others.map { if (it.key == key) it.copy(target = target) else it }
        assertEquals(rules.toList(), Twins(table, glossary, "hi").faults().map { it.rule }, target)
    }
}
