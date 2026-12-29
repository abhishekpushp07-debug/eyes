package studio.script.model.words

import kotlin.test.Test
import kotlin.test.assertEquals

/** The tools of the paper describe. Whether something proves anything is for the player to say. */
internal class PaperWordsTest {
    private val lines = P59Words.words.lines.toMap()

    @Test
    fun noLineContainsAVerdict() = assertEquals(emptyMap(), told(lines, VERDICTS))

    @Test
    fun theLineOfTheFirstTouchSaysWhatToDoAndNeverWhatIsThere() {
        val first = lines.filterKeys { it.startsWith("paper.start.") }
        assertEquals(TABLES, first.keys.map { it.substringAfterLast('.') }.toSet())
        assertEquals(emptyMap(), told(first, FOUND))
    }

    private fun told(
        lines: Map<String, Line>,
        words: String,
    ): Map<String, List<String>> {
        val listed = words.split(" ").toSet()
        return lines
            .mapValues { (_, line) ->
                listOf(line.hinglish, line.hindi, line.english)
                    .flatMap { it.lowercase().split(BETWEEN) }
                    .filter { it in listed }
            }.filterValues { it.isNotEmpty() }
    }

    private companion object {
        val BETWEEN = Regex("""[^\p{L}\p{M}\p{N}]+""")
        val TABLES = setOf("machine", "tear", "fold", "bar", "light", "layers")
        val VERDICTS =
            "wrong correct match matches proof clue evidence fake forged suspicious " +
                "sahi galat saboot suraag nakli jaali shak सही ग़लत गलत सबूत सुराग़ सुराग नक़ली नकली जाली शक"
        val FOUND =
            "pressed hidden rubbed watermark ink number daba chhupa mitaya syaahi watermark दबा छुपा छिपा मिटाया स्याही वॉटरमार्क"
    }
}
