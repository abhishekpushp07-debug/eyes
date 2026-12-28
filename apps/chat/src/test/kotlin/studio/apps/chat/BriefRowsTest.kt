package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BriefRowsTest {
    @Test
    fun repeatedDrawsAgreeButAConflictStaysUnknownWithinItsTheme() {
        val rows = mutableMapOf<String, String?>()
        val light = "slot=0 dark=false"
        val dark = "slot=0 dark=true"
        val original = "visible=0-13 ellipsis=false"
        rows.recordCanvas(light, original)
        rows.recordCanvas(light, original)
        rows.recordCanvas(dark, original)
        assertEquals(original, rows[light])

        rows.recordCanvas(light, "visible=0-12 ellipsis=true")
        rows.recordCanvas(light, original)
        assertTrue(light in rows && rows[light] == null)
        assertEquals(original, rows[dark])
    }
}
