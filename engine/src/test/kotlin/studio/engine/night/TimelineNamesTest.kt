package studio.engine.night

import org.junit.Test
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import kotlin.test.assertEquals

/** A line of the board is headed by the name under which the phone in hand has saved its person. */
internal class TimelineNamesTest {
    private val owner = nightCast.contacts.first().id
    private val neighbour = ContactId(NEIGHBOUR.value)

    private fun lanes(phone: String): List<String?> {
        val saved = mapOf(neighbour to "Do not answer")
        val chats = nightCast.threads.map { it.id }
        val devices =
            listOf(
                Device(PhoneId("mine"), owner, chats),
                Device(PhoneId("his"), owner, emptyList(), names = saved),
            )
        val title =
            nightTitle().copy(tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))))
        val turns = PhoneTurns.TABLE.encode(PhoneTurns(PhoneId(phone), owner))
        val pack = nightPack(nightTable)
        return Night(pack.withTables(pack.tables + (PhoneTurns.TABLE.name to turns)), title = title).use { night ->
            night.keep("home")
            night.board().lanes.map { it.name }
        }
    }

    @Test
    fun aLineIsCalledAsHisPhoneCallsThePerson() {
        assertEquals(listOf<String?>("Neighbour"), lanes("mine"))
        assertEquals(listOf<String?>("Do not answer"), lanes("his"))
    }
}
