package studio.engine

import studio.engine.director.Pace
import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.social.Social
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals

/** Whose phone it is may be said only of somebody whose name has stood before the player. Nell owns the second phone. */
internal class OwnerMetTest {
    private val fixture = sample()
    private val ash = ContactId("ash")
    private val nell = ContactId("nell")
    private val kit = ContactId("kit")
    private val chat = ThreadId("nell")
    private val group = ThreadId("desk")
    private val archive = ThreadId("old-desk")

    @Test
    fun aNameSeenBeforeTheChangeIsKnown() {
        assertEquals(nell, owner(FIRST, say(chat, nell), change(SECOND, kit)))
        assertEquals(nell, owner(FIRST, say(group, nell), change(SECOND, kit)))
        assertEquals(ash, owner(FIRST, change(SECOND, kit), change(FIRST, ash)), "His own is always his own")
    }

    @Test
    fun theFirstWordAfterTheChangeIsTooLate() {
        assertEquals(null, owner(FIRST, change(SECOND, kit), say(chat, nell)))
        assertEquals(nell, owner(FIRST, change(SECOND, kit), say(chat, nell), change(FIRST, ash), change(SECOND, kit)))
    }

    /** While he was Nell he wrote under her name, and nobody told him that name. */
    @Test
    fun whatHeWroteAsHerTellsHimNothing() {
        val asNell = arrayOf(change(SECOND, nell), say(chat, nell), change(FIRST, ash), change(SECOND, nell))
        assertEquals(null, owner(SECOND, *asNell))
    }

    @Test
    fun whereNoNameStandsNobodyIsMet() {
        assertEquals(null, owner(FIRST, say(group, kit), change(SECOND, kit)), "Somebody else spoke in the group")
        assertEquals(
            null,
            owner(FIRST, say(archive, nell), change(SECOND, kit)),
            "A chat of the past waits for its file",
        )
        assertEquals(null, owner(NEVER_HELD, say(chat, nell), change(SECOND, kit)), "It came to a phone he never held")
    }

    /** Two phones lie there and neither is in the hand yet: what he has read a moment ago counts. */
    @Test
    fun theOwnerOfAPhoneThatOnlyLiesThereIsAskedTheSame() {
        fun lying(vararg steps: List<Op>) =
            listOf(FIRST, SECOND, NEVER_HELD).map { phone ->
                played(FIRST, *steps) { title, frame -> Phones.ownerMet(title, frame, Social.Past.None, phone)?.id }
            }
        assertEquals(listOf(ash, null, null), lying(say(group, kit)))
        assertEquals(listOf(ash, nell, null), lying(say(group, kit), say(chat, nell)))
    }

    private fun owner(
        lies: PhoneId,
        vararg steps: List<Op>,
    ) = played(lies, *steps) { title, frame -> Phones.ownerMet(title, frame, Social.Past.None)?.id }

    /** All conversations lie on the phone [lies]. */
    private fun played(
        lies: PhoneId,
        vararg steps: List<Op>,
        ask: (TitlePack, SessionState) -> ContactId?,
    ): ContactId? {
        val story = steps.flatMap { it }
        val owners = mapOf(FIRST to ash, SECOND to nell, NEVER_HELD to kit)
        val devices =
            owners.map { (id, who) -> Device(id, who, listOf(chat, group, archive).takeIf { id == lies }.orEmpty()) }
        val phones = PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))
        val turns = PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(FIRST, ash))
        val pack = EpisodePack(fixture.second.header, story + Op.Lock("End", true)).withTables(mapOf(turns))
        val title = fixture.first.copy(tables = mapOf(phones))
        return (title to pack).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            // Behind each change stands a lock, and a message waits until its conversation is looked at.
            repeat(story.size) {
                time.perform(Intent.Unlock())
                val notices = time.director.state.value.director.notices
                time.perform(Intent.Focus(notices.lastOrNull()?.context))
            }
            val frame = time.director.state.value
            assertEquals(SessionStatus.EPISODE_ENDED, frame.status)
            ask(title, frame)
        }
    }

    private fun say(
        thread: ThreadId,
        from: ContactId,
    ) = listOf(Op.Enter(OpContext.InThread(thread)), Op.Say(from, Body.Text("Hello")))

    private fun change(
        phone: PhoneId,
        holder: ContactId,
    ) = listOf(Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to phone.value, "holder" to holder.value))))

    private companion object {
        val FIRST = PhoneId("ash")
        val SECOND = PhoneId("nell")
        val NEVER_HELD = PhoneId("kit")
    }
}
