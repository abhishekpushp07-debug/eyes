package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.selectMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Synthetic row keys and a single 48 dp touch target reused for another row.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class RetiredSelectionTest {
    @Test
    fun longClickCannotSelectTheReplacementMessage() {
        val selected = Selection({})
        val row = mutableStateOf(9L)
        withConversation(content = {
            Box(Modifier.size(48.dp).selectMessage(row.value, selected, "Select"))
        }) { view ->
            fun select(): () -> Boolean {
                val node = view.chatNodes().single { it.config.getOrNull(SemanticsActions.OnLongClick) != null }
                return checkNotNull(node.config[SemanticsActions.OnLongClick].action)
            }
            val held = select()
            row.value = 10L
            view.layoutChat()
            assertFalse(held())
            assertEquals(null, selected.key)
            assertTrue(select()())
            assertEquals(10L, selected.key)
        }
    }

    @Test
    fun removingASelectedRowRetiresBothActions() {
        val selected = Selection({})
        val visible = mutableStateOf(true)
        withConversation(content = {
            if (visible.value) Box(Modifier.size(48.dp).selectMessage(9L, selected, "Select"))
        }) { view ->
            val node = view.chatNodes().single { it.config.getOrNull(SemanticsActions.OnLongClick) != null }
            val select = checkNotNull(node.config[SemanticsActions.OnLongClick].action)
            val clear = checkNotNull(node.config[SemanticsActions.OnClick].action)
            assertTrue(select())
            visible.value = false
            selected.windowChanged { visible.value }
            view.layoutChat()
            selected.longPress(10L)
            assertFalse(clear())
            assertFalse(select())
            assertEquals(10L, selected.key)
        }
    }
}
