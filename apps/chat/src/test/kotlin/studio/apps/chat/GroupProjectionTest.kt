package studio.apps.chat

import studio.apps.chat.info.GroupInfo
import studio.apps.chat.info.GroupProfile
import studio.apps.chat.info.GroupProjection
import studio.apps.chat.info.GroupWords
import studio.apps.chat.info.InfoLine
import studio.apps.chat.info.InfoSection
import studio.apps.chat.info.InfoTarget
import studio.apps.chat.info.groupProjection
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.InfoPage
import studio.script.model.ir.MemberDatePrecision
import studio.script.model.ir.Membership
import studio.script.model.ir.PastMember
import studio.script.model.ir.PinnedEntry
import studio.script.model.ir.reveal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Sequence numbers and times below are synthetic points in the reveal order.
@Suppress("MagicNumber")
internal class GroupProjectionTest {
    private val player = ContactId("a")
    private val guest = ContactId("b")
    private val label = sampleRow(1).label.copy(kind = ThreadKind.GROUP)
    private val first = StoryInstant(1)
    private val page = InfoPage(label.id, player, first, "Topic", listOf(PinnedEntry("one", "Rule")), emptyList(), 1)
    private val joined = Membership(label.id, guest, StoryInstant(2), 2, true)
    private val left = Membership(label.id, guest, StoryInstant(3), 3, false)
    private val words =
        object : GroupWords {
            override val pins = "Pins"
            override val current = "Roster"
            override val past = "Previous"
            override val you = "You"
            override val removed = "Removed"

            override fun admin(name: String): String = "$name (admin)"

            override fun pin(text: String): String = "• $text"

            override fun created(
                name: String,
                at: StoryInstant,
                dated: Boolean,
            ): String = "$name ${at.epochMinute}"

            override fun added(
                at: StoryInstant,
                dated: Boolean,
            ): String = "+${at.epochMinute}"

            override fun removed(
                at: StoryInstant,
                dated: Boolean,
            ): String = "-${at.epochMinute}"
        }

    @Test
    fun publishedPageAndAdminListRetainTheirOriginalSnapshot() {
        val admins = mutableSetOf(guest)
        val profile = GroupProfile(label, admins)
        val dates = mutableListOf("entered")
        val members = mutableListOf(InfoLine("guest", dates))
        val sections = mutableListOf(InfoSection("Roster", members))
        val published = GroupInfo(label, "created", null, sections)

        admins.clear()
        dates.clear()
        members.clear()
        sections.clear()

        assertEquals(setOf(guest), profile.admins)
        assertEquals(
            listOf("entered"),
            published.sections
                .single()
                .rows
                .single()
                .details,
        )
    }

    private val projection = GroupProjection(words, listOf(Contact(guest, guest.value)), player)

    private fun visible(through: Long) =
        assertNotNull(page.reveal(through, mapOf(player to first), listOf(joined, left)))

    @Test
    fun revealIsScopedToTheRequestedGroup() {
        val data = visible(2)
        assertNull(projection.render(label.copy(id = ThreadId("other")), data, emptySet()))
        assertNull(projection.render(label.copy(kind = ThreadKind.CHAT), data, emptySet()))
        val view = assertNotNull(projection.render(label, data, setOf(player)))
        assertEquals("You 1", view.creation)
        assertEquals(InfoTarget("created"), view.targets?.creation)
        assertEquals(InfoTarget("description"), view.targets?.description)
        val pin =
            view.sections
                .first()
                .rows
                .single()
        assertEquals("• Rule", pin.text)
        assertEquals(InfoTarget("one"), pin.target)
        assertEquals(listOf("You (admin)", "b"), view.sections[1].rows.map { it.text })
        assertTrue(
            view.sections
                .last()
                .rows
                .isEmpty(),
        )
    }

    @Test
    fun anonymousNamesStayHiddenForAdminsAndFormerMembers() {
        val hidden = Contact(guest, "Guest", kind = ContactKind.UNKNOWN_NUMBER)
        val safe = GroupProjection(words, listOf(hidden), player)
        val roster = assertNotNull(safe.render(label, visible(2), setOf(guest)))
        val history = assertNotNull(safe.render(label, visible(3), emptySet()))
        assertEquals(listOf("You", "•••• (admin)"), roster.sections[1].rows.map { it.text })
        assertEquals(
            listOf("••••"),
            history.sections
                .last()
                .rows
                .map { it.text },
        )
    }

    @Test
    fun eventTargetsAndBothStampsAppearOnlyAfterRemoval() {
        val view = assertNotNull(projection.render(label, visible(3), emptySet()))
        assertEquals(
            "You",
            view.sections[1]
                .rows
                .single()
                .text,
        )
        val past =
            view.sections
                .last()
                .rows
                .single()
        assertEquals("b", past.text)
        assertEquals(listOf("+2", "-3"), past.details)
        assertEquals(InfoTarget("event-3"), past.target)
    }

    @Test
    fun formerMembersKeepDatePrecisionAndInitialRemovalHasItsOwnLine() {
        val midnight = StoryInstant(0)
        val authored = PastMember("past", guest, midnight, midnight, MemberDatePrecision(added = true))
        val evidence = InfoPage(label.id, player, midnight, "", emptyList(), listOf(authored), 0, createdDated = true)
        val visible = assertNotNull(evidence.reveal(3, mapOf(guest to null), listOf(left)))
        val cast = Cast(listOf(Contact(player, "Player", kind = ContactKind.ME), Contact(guest, "Guest")))
        val group = assertNotNull(cast.groupProjection(Lexicons.defaults))
        val view = assertNotNull(group.render(label, visible, emptySet()))
        assertEquals("Created by You · 1 Jan 1970", view.creation)
        assertEquals(
            listOf(listOf("Added 1 Jan 1970", "Removed 1 Jan 1970 · 00:00"), listOf("Removed")),
            view.sections
                .last()
                .rows
                .map { it.details },
        )
        assertEquals(
            InfoTarget("event-3"),
            view.sections
                .last()
                .rows
                .last()
                .target,
        )
    }
}
