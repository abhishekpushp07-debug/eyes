package studio.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pill
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.notify.reminderLabel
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
        val alarm = Op.Sys(SysEvent("reminder", mapOf("label" to "Alarm")), StoryInstant(630L))
        NoticePlayback(listOf(Op.Enter(chat), alarm)).use { live ->
            val selected = mutableStateOf(live.select())
            val record = live.view.items(chat).single() as Item.Pill
            val label = checkNotNull(record.reminderLabel(chat.id))
            withShell({
                StudioTheme(arrivalTitle.manifest.phone) {
                    val theme = arrivalTheme()
                    Column {
                        selected.value.notices.singleOrNull()?.let { row ->
                            val group = NoticeGroup(row, 1)
                            val dismiss = { seq: Long -> selected.value = live.select(dismissed = setOf(seq)) }
                            noticeCard(group, theme.alert, announce = true) { it.context.tap({}, dismiss) }
                            noticeCard(group, theme.lock.card) { it.context.tap({}, dismiss) }
                        }
                        Pill(label, Icons.Clock)
                    }
                }
            }) { view ->
                val surfaces = view.shellNodes().filter { it.noticeDescription() != null }
                val body = "“Alarm”, 10:30"
                assertEquals(listOf(body, "$body, dismiss"), surfaces.map { it.noticeDescription() })
                val action = surfaces.first().config[SemanticsActions.OnClick].action
                assertTrue(action?.invoke() == true)
                view.settleShell()
                assertTrue(view.shellNodes().none { it.noticeDescription() != null })
                assertTrue("“Alarm” · 10:30" in view.shellText())
            }
        }
    }
}
