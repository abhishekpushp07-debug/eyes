package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.thread.MembershipKind
import studio.apps.chat.thread.MembershipLine
import studio.apps.chat.thread.MembershipWords
import studio.apps.chat.thread.membershipPill
import studio.kernel.Lexicon
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MembershipPillsShotsTest {
    @Test
    fun allSixPillsUseStructuredNamesAndTitleLanguage() {
        val entries = MembershipKind.entries.associate { it.name to "{actor} ${it.name} {target}" }
        val words = MembershipWords(Lexicon(entries)) { it.name }
        val events = MembershipKind.entries.map { MembershipLine(it, "Sender", "Member") }
        withConversation(content = {
            Column {
                events.forEach { membershipPill(it, words, sampleStyle().palette.detail, Color.LightGray) }
            }
        }) { view ->
            assertEquals(6, view.chatTexts().size)
            assertEquals(events.map { "Sender ${it.kind.name} Member" }, view.chatTexts())
        }
    }
}
