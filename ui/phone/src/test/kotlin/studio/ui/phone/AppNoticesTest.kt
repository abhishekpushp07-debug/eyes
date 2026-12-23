package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.ui.phone.notify.AppNotice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class AppNoticesTest {
    @Test
    fun quoteGetsItsOwnLineAndTapOnlyDismisses() {
        val row = AppNotice(AppId("app"), "Alerts", "From desk “News” today", AssetId("icon"))
        assertEquals(listOf("From desk", "“News”", "today"), row.lines)
        assertTrue(row.tap().dismissed)
        assertEquals(row.icon, row.tap().icon)
    }

    @Test
    fun fallbackInitialPreservesClustersAndUnbalancedQuotesSurvive() {
        val row = AppNotice(AppId("other"), "👩🏽‍💻 Desk", "8 updates")
        assertEquals("👩🏽‍💻", row.letter)
        assertEquals(listOf("8 updates"), row.lines)
        val malformed = "From \"desk"
        assertEquals(listOf(malformed), row.copy(text = malformed).lines)
    }
}
