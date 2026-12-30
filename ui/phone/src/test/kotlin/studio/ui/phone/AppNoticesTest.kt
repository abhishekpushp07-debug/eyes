package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.script.model.ir.OpContext
import studio.ui.phone.notify.AppNotice
import studio.ui.phone.notify.NoticeTarget
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class AppNoticesTest {
    @Test
    fun whatStandsBeforeTheFirstDotHasTheFirstLine() {
        val row = AppNotice(AppId("app"), "Halt", "Trip card “Summer” · Found in your texts: third pot · jetty")
        assertEquals(listOf("Trip card “Summer”", "Found in your texts: third pot · jetty"), row.lines)
    }

    @Test
    fun quoteGetsItsOwnLineAndATapLeadsToTheApp() {
        val row = AppNotice(AppId("app"), "Alerts", "From desk “News” today", AssetId("icon"))
        assertEquals(listOf("From desk", "“News”", "today"), row.lines)
        val target = NoticeTarget.External(1L, row)
        val dismissed = mutableListOf<Long>()
        val opened = mutableListOf<OpContext>()
        target.tap(opened::add, dismissed::add)
        assertEquals<List<OpContext>>(listOf(OpContext.InApp(AppId("app"))), opened)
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
