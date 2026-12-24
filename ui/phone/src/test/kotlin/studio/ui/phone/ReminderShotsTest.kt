package studio.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.ui.phone.notify.ReminderRow
import studio.ui.phone.notify.reminderPill
import studio.ui.phone.notify.reminderSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Sample clock and row identifiers are synthetic.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ReminderShotsTest {
    @Test
    fun tapClearsBothSurfacesAndKeepsPill() {
        val thread = ThreadId("open")
        val row = mutableStateOf(ReminderRow(1L, "Alarm", StoryClock(630), thread))
        val palette = noticeStyle(false).palette
        withShell({
            Column {
                reminderSurface(row.value, palette, "Banner", true) { row.value = it }
                reminderSurface(row.value, palette, "Lock", false) { row.value = it }
                reminderPill(row.value, thread, palette)
            }
        }) { view ->
            val surfaces = view.shellNodes().filter { it.noticeDescription() != null }
            assertEquals(listOf("Banner", "Lock"), surfaces.map { it.noticeDescription() })
            assertTrue(
                surfaces
                    .first()
                    .config[SemanticsActions.OnClick]
                    .action
                    ?.invoke() == true,
            )
            view.settleShell()
            val remaining = view.shellNodes()
            assertTrue(remaining.none { it.noticeDescription() != null })
            val texts = remaining.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            assertEquals("“Alarm” · 10:30", texts.single().text)
        }
    }
}
