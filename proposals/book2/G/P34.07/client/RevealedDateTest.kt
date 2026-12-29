package studio.searchclient

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.engine.search.DateTokens
import studio.engine.search.DayKey
import studio.script.model.DateForms
import studio.script.model.DateRecognizer

class RevealedDateTest {
    @Test fun vocabularyIsCapturedOnceAndFieldsStaySeparate() {
        val months = mutableMapOf("Feb" to 2)
        val forms = DateForms(months, listOf("/"), listOf("ko"))
        val tokens = DateTokens(forms)
        months.clear()
        val fields = listOf("29", "Feb 2016", "29 Feb 2016, 29/02/2016", "29 ko")
        val hits = fields.flatMapIndexed { index, text -> tokens.keys(text).map { index to it } }
        assertEquals(listOf(2 to DayKey(29, 2, 2016), 3 to DayKey(29, null, null)), hits)
    }

    @Test fun compilerAndIndexShareOneVocabularyWithoutSharingPostings() {
        val forms = DateForms(mapOf("Feb" to 2), listOf("/"), listOf("ko"))
        val scanner = DateRecognizer(forms)
        val text = "29 Feb 2016, 29/2/2016, 29 ko, 29/2/2019"
        val occurrences = mutableListOf<DayKey>()
        scanner.scan(text) { d, m, y -> occurrences.add(DayKey(d, m, y)) }
        val leap = DayKey(29, 2, 2016)
        assertEquals(listOf(leap, leap, DayKey(29, null, null)), occurrences)
        assertEquals(occurrences.toSet(), DateTokens(forms).keys(text))
    }
}
