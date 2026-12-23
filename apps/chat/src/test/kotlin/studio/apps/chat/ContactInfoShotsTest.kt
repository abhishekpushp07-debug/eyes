package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.ContactInfo
import studio.apps.chat.info.InfoLine
import studio.apps.chat.info.InfoSection
import studio.apps.chat.info.contactInfoScreen
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ContactInfoShotsTest {
    @Test
    fun onlyKnownContactsCanOpenMedia() {
        val page = sampleContact()
        val opened = mutableListOf<ThreadId>()
        withConversation(content = { contactInfoScreen(page, sampleStyle(), opened::add) }) { view ->
            val action = view.chatNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick) }.single()
            assertTrue(action.action?.invoke() == true)
            assertEquals(listOf(page.contact.id), opened)
            assertTrue(view.chatTexts().containsAll(listOf("About", "First", "Second")))
        }
        val unknown = ContactInfo.Unknown("+00••", "Unavailable")
        withConversation(content = { contactInfoScreen(unknown, sampleStyle(), opened::add) }) { view ->
            assertEquals(listOf("+00••", "Unavailable"), view.chatTexts())
            assertTrue(view.chatNodes().none { it.config.getOrNull(SemanticsActions.OnClick) != null })
        }
    }
}

// Sample values exercise the full page without private inputs.
@Suppress("MagicNumber")
internal fun sampleContact(): ContactInfo.Known {
    val common = InfoSection("Groups", listOf(InfoLine("First"), InfoLine("Second")))
    return ContactInfo.Known(sampleRow(1).label, "+00••", "About", "3 media", common)
}
