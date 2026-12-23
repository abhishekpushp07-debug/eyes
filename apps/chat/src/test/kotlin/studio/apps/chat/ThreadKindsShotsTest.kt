package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ROW_HEIGHT_DP
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadKinds
import studio.apps.chat.list.threadRow
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ThreadKindsShotsTest {
    @Test
    fun everyKindKeepsBoundsAndItsIdentity() {
        val adapter = ThreadKinds({ sender, body -> "$sender: $body" }, { "$it · old chat" })
        val all =
            ThreadKind.entries.mapIndexed { index, kind ->
                val base = sampleRow(index)
                val label = base.label.copy(kind = kind)
                adapter.decorate(base.copy(label = label, unread = 3), "First Last")
            }
        assertEquals("First: Preview 1", all.single { it.label.kind == ThreadKind.GROUP }.preview)
        assertEquals(0, all.single { it.label.kind == ThreadKind.ARCHIVE }.unread)
        for (dark in listOf(false, true)) {
            withConversation(content = {
                Column {
                    all.forEach { data ->
                        val style = adapter.style(data.label.kind, sampleStyle(dark), Color.Blue)
                        threadRow(data, mutableStateOf(true), style, RowActions({}))
                    }
                }
            }) { view ->
                val rows = view.chatNodes().filter { it.chatLabel() != null }
                assertEquals(all.size, rows.size)
                assertTrue(rows.all { it.size.height == ROW_HEIGHT_DP })
                val archive = rows.single { it.chatLabel().orEmpty().contains("old chat") }
                assertTrue(archive.chatLabel().orEmpty().contains("Preview"))
            }
        }
    }
}
