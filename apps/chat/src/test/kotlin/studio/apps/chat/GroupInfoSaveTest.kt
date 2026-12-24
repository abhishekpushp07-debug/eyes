package studio.apps.chat

import kotlinx.coroutines.runBlocking
import studio.apps.chat.info.GroupFilter
import studio.apps.chat.info.groupInfoExcerpt
import studio.apps.chat.info.groupProjection
import studio.apps.chat.list.ThreadLabel
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Membership
import studio.script.model.ir.reveal
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class GroupInfoSaveTest {
    private val player = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val guest = Contact(ContactId("guest"), "55539172", kind = ContactKind.UNKNOWN_NUMBER)
    private val group = ThreadId("group")
    private val thread =
        ThreadDef(group, "Crew", ThreadKind.GROUP, "Crew", AppId("chat"), listOf(player.id, guest.id))
    private val cast = Cast(listOf(player, guest), listOf(thread))
    private val words = Lexicons.layered(emptyMap()).value
    private val start = StoryInstant(FIRST)
    private val page = InfoPage(group, player.id, start, "Topic", emptyList(), emptyList(), FIRST)
    private val removed = Membership(group, guest.id, StoryInstant(SECOND), SECOND, false)

    private fun visible(through: Long) =
        assertNotNull(page.reveal(through, mapOf(guest.id to start), listOf(removed)))

    @Test
    fun membersAndFormerMembersUseOnlyTheMaskedRevealedLabels() =
        runBlocking {
            val current = visible(FIRST)
            val after = visible(SECOND)
            val member = InfoTarget(group, "member:guest")
            val event = InfoTarget(group, "event-$SECOND")
            assertEquals("Crew" to "••••", cast.groupInfoExcerpt(words, current, member))
            assertNull(cast.groupInfoExcerpt(words, after, member))
            assertNull(cast.groupInfoExcerpt(words, current, event))
            assertNull(cast.groupInfoExcerpt(words, after, event.copy(thread = ThreadId("other"))))
            val saved = assertNotNull(cast.groupInfoExcerpt(words, after, event))
            assertFalse(guest.name in saved.second)
            val projection = assertNotNull(cast.groupProjection(words))
            val header = ThreadLabel(group, ThreadKind.GROUP, "Crew")
            val shown = assertNotNull(projection.render(header, after, emptySet()))
            val find = GroupFilter(EmptyCoroutineContext).forPage(shown)
            val line = find("Removed").single()
            assertEquals(event.row, line.bookmark?.key)
            assertEquals((listOf(line.text) + line.details).joinToString("\n"), saved.second)
            assertEquals("description", find("topic").single().bookmark?.key)
        }

    private companion object {
        const val FIRST = 1L
        const val SECOND = 2L
    }
}
