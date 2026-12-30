package studio.script.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneSkin
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

internal class PhonesTableTest {
    private val ash = ContactId("ash")
    private val kit = ContactId("kit")
    private val room = ThreadId("ash-room")
    private val hall = ThreadId("kit-room")
    private val first = Device(PhoneId("ash"), ash, listOf(room))
    private val second = Device(PhoneId("kit"), kit, listOf(hall), PhoneSkin.KEYPAD, names = mapOf(ash to "Work"))
    private val phones = PhonesTable(listOf(first, second))

    @Test
    fun aTitleFindsThePhoneOfAConversation() {
        val title = title(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(phones))
        val read = PhonesTable.TABLE.of(title)
        assertEquals(phones, read)
        assertEquals(second, read?.deviceOf(hall))
        assertEquals(first, read?.device(PhoneId("ash")))
        assertNull(read?.deviceOf(ThreadId("elsewhere")))
        assertNull(PhonesTable.TABLE.of(title()))
    }

    /** Two phones that share a conversation would answer "whose phone is this" twice. */
    @Test
    fun oneConversationLiesOnOnePhoneAndADamagedTableIsAbsent() {
        val shared = listOf(first, second.copy(threads = listOf(room)))
        assertFailsWith<IllegalArgumentException> { PhonesTable(shared) }
        assertFailsWith<IllegalArgumentException> { PhonesTable(listOf(first, first)) }
        assertFailsWith<IllegalArgumentException> { PhonesTable(emptyList()) }
        val loose = StoryTable("phones", Loose.serializer()).encode(Loose(shared))
        assertNull(PhonesTable.TABLE.of(title("phones" to loose)))
    }

    /** A table that says nothing of folders keeps every byte. */
    @Test
    fun aFolderLiesOnOnePhoneAndOneThatNobodyNamesOnTheFirst() {
        val bag = second.copy(folders = listOf("bag"))
        val own = PhonesTable(listOf(first.copy(folders = listOf("desk")), bag))
        assertEquals(own, PhonesTable.TABLE.of(title(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(own))))
        assertEquals(
            listOf(first.id, second.id, first.id),
            listOf("desk", "bag", "shelf").map { own.deviceOfFolder(it).id },
        )
        assertEquals(first, phones.deviceOfFolder("bag"))
        assertFalse("folders" in PhonesTable.TABLE.encode(phones).toString())
        assertFailsWith<IllegalArgumentException> { PhonesTable(listOf(first.copy(folders = listOf("bag")), bag)) }
        assertFailsWith<IllegalArgumentException> { PhonesTable(listOf(first.copy(folders = listOf("bag", "bag")))) }
    }

    @Test
    fun whatCameWhileThePhoneLayAwayIsKnownByItsOperation() {
        val turns = PhoneTurns(first.id, ash, listOf(PhoneTurns.Away(second.id, FROM, TO)))
        assertEquals(second.id, turns.away(FROM)?.phone)
        assertEquals(second.id, turns.away(TO)?.phone)
        assertNull(turns.away(FROM.dec()))
        assertNull(turns.away(TO.inc()))
        assertFailsWith<IllegalArgumentException> { PhoneTurns.Away(second.id, TO, FROM) }
        assertFailsWith<IllegalArgumentException> { PhoneTurns.Copy(TO, TO) }
    }

    @Serializable
    private data class Loose(
        @SerialName("phone") val devices: List<Device>,
    )

    private fun title(vararg tables: Pair<String, JsonObject>): TitlePack {
        val seasons = listOf(SeasonDef(SeasonId("s1"), "", emptyList()))
        val manifest = TitleManifest(TitleId("sample"), "Sample", ONE, ONE, seasons = seasons)
        val catalog = CatalogEntry.from(manifest)
        return TitlePack(
            manifest,
            Cast(emptyList()),
            emptyMap(),
            catalog,
            emptyMap(),
            emptyMap(),
            false,
            tables = tables.toMap(),
        )
    }

    private companion object {
        const val ONE = 1
        const val FROM = 4
        const val TO = 7
    }
}
