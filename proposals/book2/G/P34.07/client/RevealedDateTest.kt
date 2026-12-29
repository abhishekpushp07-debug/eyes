package studio.searchclient

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.engine.search.DateTokens
import studio.engine.search.DayKey
import studio.script.model.DateForms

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
}
