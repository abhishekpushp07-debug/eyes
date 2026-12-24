package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.GroupMember
import studio.apps.chat.live.groupAppearance
import studio.apps.chat.live.groupBubble
import studio.apps.chat.timeline.Spans
import studio.apps.chat.timeline.styleBody
import studio.kernel.ContactId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Twelve members, four authors and one removal. Colours belong to the snapshot.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class GroupBehaviourShotsTest {
    @Test
    fun playerMentionsAndRemovedSendersUseOriginalPresentation() {
        val roster = List(12) { GroupMember(ContactId("member-$it"), "Member$it", Color.Blue, null) }.toMutableList()
        val player = roster.first().id
        val body = "@Member0"
        val spans = Spans(roster.associate { it.name to it.id }, player, true, "unavailable").collect(body)
        val passage = roster.take(4).map { groupAppearance(it, player, true, true, spans) }
        val removed = roster.removeAt(2)
        assertNull(passage.first().name)
        assertFalse(passage.first().avatar)
        assertEquals(removed, passage[2].member)
        assertEquals(removed.name, passage[2].name)
        assertTrue(passage[2].mentionBadge)
        val middle = groupAppearance(roster.last(), player, false, false, emptyList())
        assertNull(middle.name)
        assertFalse(middle.avatar)
        val styled = styleBody(body, spans, Color.Blue)
        assertEquals(1, styled.text.spanStyles.size)
        val passageFrame: @Composable () -> Unit = {
            Column {
                for (row in passage) {
                    groupBubble(row, { BasicText(it.name.take(1)) }) { name, color ->
                        Column {
                            if (name != null) BasicText(name, style = TextStyle(color = color))
                            BasicText(styled.text)
                        }
                    }
                }
            }
        }
        withConversation(content = passageFrame) { view -> assertEquals(360, view.captureChat().width) }
        cardShot("live-groupbehaviour", content = passageFrame)
    }
}
