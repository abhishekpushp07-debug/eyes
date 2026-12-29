package studio.script.compiler

import org.junit.Rule
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.PhoneSkin
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** From the writer's notes to the packs: whose conversation, whose turn, what minute, and what lay waiting. */
@Suppress("MagicNumber")
internal class PhoneScriptTest {
    @get:Rule
    val rig = PhoneRig()

    private fun EpisodePack.turns() =
        ops.filterIsInstance<Op.Sys>().filter { it.event.kind == StoryEvents.HANDOVER }.map {
            it.event.fields to
                it.at?.clock.toString()
        }

    @Test
    fun theSameTwoPeopleHaveAConversationOnEachOfTheirPhones() {
        val (title, pack) = rig.played(PhoneRig.HOUR)
        val phones = assertNotNull(PhonesTable.TABLE.of(title))
        assertEquals(listOf("ash", "kit"), phones.devices.map { it.id.value })
        assertEquals(
            listOf("ash-kit", "ash-crew"),
            phones.devices
                .first()
                .threads
                .map { it.value },
        )
        assertEquals(
            listOf("kit-ash", "kit-crew"),
            phones.devices
                .last()
                .threads
                .map { it.value },
        )
        val members = title.cast.threads.associate { it.id.value to it.members.map { who -> who.value } }
        assertEquals(listOf("self", "kit"), members["ash-kit"])
        assertEquals(listOf("self", "ash"), members["kit-ash"])
        assertEquals(listOf("self", "kit", "nana"), members["ash-crew"])
        assertEquals(listOf("self", "ash", "nana"), members["kit-crew"])
        assertEquals(phones.devices.flatMap { it.threads }, title.cast.threads.map { it.id })
        assertEquals(
            "Kit",
            title.cast.threads
                .first()
                .title,
        )
        val said = pack.ops.filterIsInstance<Op.Say>().map { it.from.value }
        assertEquals(listOf("kit", "self", "ash", "self", "self", "nana", "kit", "nana"), said)
    }

    @Test
    fun anEpisodeBeginsWithItsFirstPhoneAndEveryLaterChangeIsARow() {
        val (_, pack) = rig.played(PhoneRig.HOUR)
        val turns = assertNotNull(PhoneTurns.TABLE.of(pack))
        assertEquals("ash", turns.phone.value)
        assertEquals("ash", turns.holder.value)
        assertEquals(listOf(turn("kit") to "09:20", turn("ash") to "09:05"), pack.turns())
        val away = turns.away.single()
        assertEquals(PhoneId("kit"), away.phone)
        val waiting = pack.ops.subList(away.from, away.to.inc()).filterIsInstance<Op.Say>()
        assertEquals(listOf("09:04", "09:06"), waiting.map { it.at?.clock.toString() })
        assertEquals(setOf("1 Jan 2030"), pack.ops.mapNotNull { (it as? Op.Say)?.at?.date?.toString() }.toSet())
    }

    /** The road with the visit gives the phone back at its end. Both roads meet with the same phone in the hand. */
    @Test
    fun aVisitBehindAFlagGivesThePhoneBack() {
        val (_, pack) =
            rig.played(
                """
                # PHONE: Ash, from 09:00
                @ Kit
                09:00 Kit: Look.
                ? Reply
                - [ok] Yes => Kit: "Good." {SEEN}
                - [ok] No => Kit: "Pity."
                % IF SEEN | he said yes
                # PHONE: Kit, from 09:05
                @ Ash
                09:06 Ash: Here.
                % END
                @ Kit
                09:10 Kit: Back.
                ! 09:11 · Kit: Later
                """,
            )
        val rows = pack.ops.indices.filter { (pack.ops[it] as? Op.Sys)?.event?.kind == StoryEvents.HANDOVER }
        assertEquals(listOf(turn("kit") to "09:05", turn("ash") to "null"), pack.turns())
        val jump = pack.ops.filterIsInstance<Op.JumpUnless>().single()
        assertTrue(rows.all { it < jump.to }, "both rows lie on the road: $rows, end at ${jump.to}")
        val back =
            pack.ops
                .drop(jump.to)
                .filterIsInstance<Op.Enter>()
                .first()
        assertEquals(OpContext.InThread(ThreadId("ash-kit")), back.context)
    }

    @Test
    fun theFileGivesEachPhoneItsLookAndAGuestHoldsOneThatIsNotTheirs() {
        val phones =
            """
            [[phone]]
            id = "red"
            owner = "ash"
            guests = ["nana"]
            names = { kit = "K." }
            [phone.profile]
            carrier = "Net"
            battery = 64
            [[phone]]
            id = "blue"
            owner = "kit"
            skin = "KEYPAD"
            """
        val script =
            PhoneRig.HOUR
                .replace("# PHONE: Ash, from 09:05", "# PHONE: Nana, from 09:05")
                .replace("Nana: Rain", "Kit: Rain")
        val (title, pack) = rig.played(script, phones)
        val (red, blue) = assertNotNull(PhonesTable.TABLE.of(title)).devices
        assertEquals("Net" to 64, red.profile?.run { carrier to battery })
        assertEquals(PhoneSkin.KEYPAD, blue.skin)
        assertEquals(mapOf("kit" to "K."), red.names.mapKeys { it.key.value })
        assertEquals(listOf("red-kit", "red-crew"), red.threads.map { it.value })
        assertEquals(mapOf("phone" to "red", "holder" to "nana") to "09:05", pack.turns().last())
    }

    /** The lock screen shows the hour at which the phone is taken up, not the one at which its first message came. */
    @Test
    fun anEpisodeThatBeginsWithWhatCameBeforeOpensAtItsOwnHour() {
        val (_, pack) =
            rig.played(
                """
                # PHONE: Ash, from 09:00
                # AWAY: 08:10 to 08:50
                @ Kit
                08:20 Kit: Are you up?
                # AWAY END
                @ Kit
                09:02 Kit: Now?
                ! 09:03 · Kit: Later
                """,
            )
        assertEquals("09:02", pack.firstAuthoredTime?.clock.toString())
    }

    @Test
    fun aTitleWithoutNotesKnowsNoPhones() {
        val (title, pack) = rig.played("@ Kit\n09:00 Kit: Look.\n! 09:01 · Kit: Later")
        assertNull(PhonesTable.TABLE.of(title))
        assertNull(PhoneTurns.TABLE.of(pack))
        assertEquals(listOf("kit", "crew"), title.cast.threads.map { it.id.value })
    }

    private fun turn(who: String) = mapOf("phone" to who, "holder" to who)
}
