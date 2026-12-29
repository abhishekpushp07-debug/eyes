package studio.script.model.seal

import org.junit.Test
import studio.kernel.TitleId
import java.security.SecureRandom
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class InvitationTest {
    private val random = SecureRandom()
    private val title = TitleId("mini")
    private val ring = KeyRing(listOf(SealedPack.TITLE_SLOT, "s1/e01").associateWith { bytes(SealedPack.KEY_BYTES) })

    private fun bytes(size: Int) = ByteArray(size).also(random::nextBytes)

    private fun invite(door: Int) = Invitation.create(door, bytes(Invitation.RANDOM_BYTES))

    private fun place(number: Int) = DoorPlace(title, number, BuildMark.create(bytes(BuildMark.LENGTH)))

    private fun wrap(
        invitation: Invitation,
        place: DoorPlace,
    ) = ring.wrap(place, invitation.keyFor(place), bytes(SealedPack.NONCE))

    @Test
    fun aCodeOpensItsOwnDoorOnly() {
        val codes = (FIRST..PANEL).map(::invite)
        val places = codes.map { place(it.door) }
        val doors = codes.zip(places, ::wrap)
        for ((code, place) in codes.zip(places)) {
            val key = code.keyFor(place)
            val open = doors.mapNotNull { KeyRing.open(it, key, title) }
            assertEquals(listOf(ring.slots), open.map { it.slots })
            assertContentEquals(ring["s1/e01"], open.single()["s1/e01"])
        }
    }

    @Test
    fun aRingCannotBeCarriedAway() {
        val code = invite(FEW)
        val place = place(FEW)
        val door = wrap(code, place)
        val key = code.keyFor(place)
        val other = place(FEW).mark.value
        assertNull(KeyRing.open(door.copy(mark = other), key, title))
        assertNull(KeyRing.open(door.copy(number = FIRST), key, title))
        assertNull(KeyRing.open(door, key, TitleId("other")))
        assertNull(KeyRing.open(door.copy(ring = door.ring.drop(FEW)), key, title))
        assertNotNull(KeyRing.open(door, key, title))
    }

    @Test
    fun everySlipOfTheFingerIsFound() {
        val signs = invite(FEW).shown.filterNot { it == '-' }
        for (place in signs.indices) {
            for (sign in ALPHABET.filterNot { it == signs[place] }) {
                val typed = signs.replaceRange(place, place.inc(), sign.toString())
                assertIs<Invitation.Reading.Slip>(Invitation.read(typed), typed)
            }
            for (other in signs.indices.filter { signs[it] != signs[place] }) {
                val typed =
                    signs
                        .toCharArray()
                        .also {
                            it[place] = signs[other]
                            it[other] = signs[place]
                        }.concatToString()
                assertIs<Invitation.Reading.Slip>(Invitation.read(typed), typed)
            }
        }
    }

    @Test
    fun readsWhileHeTypesAndInAWholeMessage() {
        val code = invite(LAST_DOOR)
        assertEquals(Invitation.Reading.Unfinished(FEW), Invitation.read(code.shown.take(FEW.inc())))
        assertEquals(LAST_DOOR, assertNotNull(Invitation.of(code.shown.lowercase().replace('-', ' '))).door)
        val message = "This one is yours only: ${code.shown}\nOpen it and tell me."
        assertEquals(code.shown, assertNotNull(Invitation.find(message)).shown)
        assertNull(Invitation.find("$message ${invite(FIRST).shown}"))
        assertNull(Invitation.find("Tomorrow then. Call me on 0000000000 or write 1234 5678."))
        assertEquals("Invitation(door=99)", code.toString())
    }

    @Test
    fun aStatementComesBackAndABrokenOneDoesNot() {
        val statement =
            SealStatement(title, FIRST, "0".repeat(HASH), listOf("s1/e01"), listOf(wrap(invite(FIRST), place(FIRST))))
        assertEquals(statement, SealStatement.read(statement.encode()))
        assertNull(SealStatement.read(statement.copy(doors = statement.doors + statement.doors).encode()))
        assertNull(SealStatement.read(statement.encode().copyOf(HASH)))
        assertNull(SealStatement.read(byteArrayOf(Byte.MIN_VALUE)))
    }

    private companion object {
        const val FIRST = 1
        const val FEW = 5
        const val PANEL = 30
        const val LAST_DOOR = 99
        const val HASH = 64
        const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    }
}
