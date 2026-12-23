package studio.apps.chat

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.GroupInfo
import studio.apps.chat.info.InfoActions
import studio.apps.chat.info.InfoLine
import studio.apps.chat.info.InfoSection
import studio.apps.chat.info.InfoTarget
import studio.apps.chat.info.groupInfoScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GroupInfoShotsTest {
    @Test
    fun bottomReadIsEmittedOnceAndTargetsAreOptIn() {
        for (dark in listOf(false, true)) {
            val scroll = ScrollState(0)
            var reads = 0
            withConversation(ChatViewport(height = 460), {
                groupInfoScreen(sampleGroup(), sampleStyle(dark), scroll, InfoActions({ reads++ }))
            }) { view ->
                assertEquals(0, reads)
                assertTrue(scroll.maxValue > 0)
                assertTrue(view.chatNodes().none { it.config.getOrNull(SemanticsProperties.Role) != null })
                scroll.dispatchRawDelta(scroll.maxValue.toFloat())
                view.settleChat()
                assertEquals(1, reads)
                scroll.dispatchRawDelta(-100f)
                view.settleChat()
                scroll.dispatchRawDelta(100f)
                view.settleChat()
                assertEquals(1, reads)
                assertTrue(view.chatTexts().containsAll(listOf("Pinned", "Past", "Removed 09:30")))
            }
        }
    }
}

// Sample values exercise the full page without private inputs.
@Suppress("MagicNumber")
internal fun sampleGroup(): GroupInfo {
    val pinned = listOf(InfoLine("First", target = InfoTarget("one")), InfoLine("Second"))
    val members = List(7) { InfoLine("Member $it") }
    val past = List(2) { InfoLine("Earlier $it", listOf("Added 08:10", "Removed 09:30")) }
    val sections = listOf(InfoSection("Pinned", pinned), InfoSection("Members", members), InfoSection("Past", past))
    return GroupInfo(sampleRow(1).label.copy(title = "Group"), "Created by member", null, sections)
}
