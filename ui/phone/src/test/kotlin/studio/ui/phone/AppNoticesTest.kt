package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.ui.phone.notify.AppNotice
import studio.ui.phone.notify.NoticeTarget
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class AppNoticesTest {
    @Test
    fun quoteGetsItsOwnLineAndTapOnlyDismisses() {
        val row = AppNotice(AppId("app"), "Alerts", "From desk “News” today", AssetId("icon"))
        assertEquals(listOf("From desk", "“News”", "today"), row.lines)
        val target = NoticeTarget.External(1L, row)
        val dismissed = mutableListOf<Long>()
        target.tap({ error("External apps do not navigate") }, dismissed::add)
        assertEquals(listOf(1L), dismissed)
        assertEquals(AssetId("icon"), target.app.icon)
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
