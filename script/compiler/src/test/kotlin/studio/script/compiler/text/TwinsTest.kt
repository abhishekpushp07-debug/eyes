package studio.script.compiler.text

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
    fun aGoodLineIsNotCalledFaulty() {
        val twice =
            listOf(
                TwinLine("a", "Theek hai, chalo.", "ठीक है, चलो।"),
                TwinLine("b", "Theek hai, chalo.", "अच्छा, चलते हैं।"),
                TwinLine("c", "Usne “Theek hai, chalo” likha", "उसने “ठीक है, चलो” लिखा"),
                TwinLine("d", "Aur woh “Theek hai, chalo” bola", "और वो “अच्छा, चलते हैं” बोला"),
            )
        assertEquals(emptyList(), rules(twice, "hi"), "one line said twice may have two translations")
        val typed =
            listOf(
                TwinLine("a", "pdf dekho, kal wali", "pdf देखो, कल वाली"),
                TwinLine("b", "Sadak pe aao", "सड़क पर आओ"),
                TwinLine("c", "“Sadak pe aao” kisne likha?", "“सड\u093cक पर आओ” किसने लिखा?"),
                TwinLine("d", "Kiran Bada bola", "किरण बड\u093cा बोला"),
            )
        assertEquals(emptyList(), rules(typed, "hi", Glossary(mapOf("Kiran Bada" to "किरण बड़ा"), setOf("PDF"))))
        val english =
            listOf(
                TwinLine("a", "Woh gate khul gaya.", "The gate opened."),
                TwinLine("b", "Tumne likha “Woh gate khul gaya”", "You wrote that “the gate opened”"),
                TwinLine("c", "Not my problem yaar.", "Not my problem yaar."),
            )
        assertEquals(emptyList(), rules(english, "en", Glossary(fixed = setOf("not my problem yaar"))))
        assertEquals(emptyList(), rules(good, "hi-IN", glossary))
    }

    /** Hindi in Latin letters is not written as Hindi is. */
    @Test
    fun hinglishIsWrittenInLatinLetters() {
        val said = TwinLine("a", "The door is open, come in.", "Darwaza khula hai, andar aao.")
        assertEquals(emptyList(), rules(listOf(said), "hi-Latn"))
        assertEquals(emptyList(), rules(listOf(said), "hi-Latn-IN"))
        val other = rules(listOf(said.copy(target = "दरवाज़ा खुला है, अंदर आओ।")), "hi-Latn").single()
        assertTrue(TwinRule.SCRIPT.says in other, other)
    }

    @Test
    fun whatIsEasilyOverlookedIsFound() {
        val lines =
            listOf(
                TwinLine("clock", "Jaldi ⏰", "जल्दी"),
                TwinLine("star", "Mast ⭐", "मस्त"),
                TwinLine("play", "▶ Suno", "सुनो"),
                TwinLine("a", "Kahan ho tum?", "कहाँ हो तुम?"),
                TwinLine("small letters", "Usne “kahan ho tum” poocha", "उसने “तुम कहाँ” पूछा"),
                TwinLine("single marks", "Usne ‘Kahan ho tum?’ poocha", "उसने ‘तुम कहाँ’ पूछा"),
                TwinLine("inside a word", "Ram so gaya", "वो आराम से सो गया"),
            )
        assertEquals(
            listOf("clock", "star", "play", "small letters", "single marks", "inside a word"),
            Twins(lines, Glossary(mapOf("Ram" to "राम")), "hi").faults().map { it.line.key },
        )
    }

    @Test
    fun aFaultSaysWhereItStandsAndWhatIsWrong() {
        val line = TwinLine("a", "Rs 40 do", "Rs 400 दो", "message 7")
        val fault = Twins(listOf(line), Glossary(), "hi").faults().single()
        assertEquals("message 7 · a · does not carry the same numbers, times and sums · [40] became [400]", "$fault")
    }

    private fun rules(
        table: List<TwinLine>,
        locale: String,
        words: Glossary = Glossary(),
    ) = Twins(table, words, locale).faults().map { "$it" }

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
