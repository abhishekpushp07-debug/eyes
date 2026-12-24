package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.eventRow
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.phone.notify.reminderLabel
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ReminderPillTest {
    @Test
    fun theRecordUsesTheSameQuotedLabelAndStoryMinuteAsTheLock() {
        val fixture = MediaSessionFixture()
        val event = SysEvent("reminder", mapOf("label" to "Break"))
        val row = Item.Pill(FIRST_EVENT, StoryInstant(NINE_PM), event)
        assertNull(row.copy(at = null).reminderLabel(fixture.thread))
        assertNull(row.copy(event = SysEvent("reminder", emptyMap())).reminderLabel(fixture.thread))
        assertNull(row.copy(event = SysEvent("other", event.fields)).reminderLabel(fixture.thread))
        fixture.playing().use { time ->
            fixture.unlock(time)
            val graph = InstalledChat(time.director, fixture.title, fixture.pack)
            val registry = PillRegistry.standard(graph.host.lex)
            withConversation(content = {
                StudioTheme { eventRow(row, graph.host, registry, fixture.thread) }
            }) { view ->
                assertTrue("“Break” · 21:00" in view.chatTexts())
            }
        }
    }

    private companion object {
        const val FIRST_EVENT = 1
        const val NINE_PM = 1_260L
    }
}
