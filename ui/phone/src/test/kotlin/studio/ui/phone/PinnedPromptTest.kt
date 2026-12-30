package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.shell.pinnedPrompt
import studio.ui.phone.shell.toolVisibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PinnedPromptTest {
    @Test
    fun promptKeepsTheDraftWhileThePlayerUsesHome() {
        var pinned by mutableStateOf(false)
        var opened by mutableStateOf(false)
        withShell({
            StudioTheme(dark = true) {
                Column {
                    if (pinned) {
                        pinnedPrompt("Find a message", "SEARCH") { pinned = false }
                        BasicText(if (opened) "Inbox" else "Home", Modifier.clickable { opened = true })
                    }
                    toolVisibility(pinned) {
                        var draft by remember { mutableStateOf("New search") }
                        BasicText(
                            draft,
                            Modifier.clickable {
                                draft = "Saved search"
                                pinned = true
                            },
                        )
                    }
                }
            }
        }) { view ->
            view.tapShell("New search")
            assertFalse("Saved search" in view.shellText())
            view.tapShell("Home")
            assertTrue("Inbox" in view.shellText())
            view.tapShell("Find a message")
            assertEquals(listOf("Saved search"), view.shellText())
        }
    }
}
