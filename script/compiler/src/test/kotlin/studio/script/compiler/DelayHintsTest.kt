package studio.script.compiler

import studio.script.compiler.sem.DelayHints
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class DelayHintsTest {
    @Test
    fun recognizesTimeLeadsSilencesAndDigits() {
        val hints = DelayHints()
        val cases =
            mapOf(
                "A minute later" to ONE,
                authorExcerpt("e5:118:67:100") to TWENTY,
                "Four minutes pass." to FOUR,
                "Nothing for a long minute." to ONE,
                authorExcerpt("e1:65:120:151") to ONE,
                "75 seconds later" to TWO,
                "4 minutes" to FOUR,
                "Twenty-one minutes pass." to TWENTY.inc(),
                "Sixty minutes later" to SIXTY,
            )
        for ((text, expected) in cases) assertEquals(expected, hints.read(text)?.storyMinutes)
        assertNull(hints.read("Later she will regret it."))
        assertNull(hints.read("Four minutes remain before the train."))
    }

    @Test
    fun acceptsTitleTimingWords() {
        val dictionary =
            Lexicons
                .layered(
                    mapOf(LexKeys.PACING_MINUTES to "minuto,minutos", LexKeys.PACING_LATER to "después"),
                ).value
        assertEquals(FOUR, DelayHints(dictionary).read("4 minutos después")?.storyMinutes)
    }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val FOUR = 4
        const val TWENTY = 20
        const val SIXTY = 60
    }
}
