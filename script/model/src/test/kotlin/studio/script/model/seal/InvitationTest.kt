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

    /** The code of another guest, a guess, and the right signs at another door: none of them makes a key that is kept. */
    @Test
    fun aWrongCodeIsNotAdmitted() {
        val code = invite(FIRST)
        val doors = listOf(wrap(code, place(FIRST)), wrap(invite(LAST_DOOR), place(LAST_DOOR)))
        val statement = SealStatement(title, FIRST, "0".repeat(HASH), "1".repeat(HASH), listOf("s1/e01"), "en", doors)
        val key = assertNotNull(statement.admit(code))
        assertEquals(ring.slots, KeyRing.open(statement.doors.first(), key, title)?.slots)
        assertNull(statement.admit(invite(FIRST)))
        assertNull(statement.admit(invite(LAST_DOOR)))
        assertNull(statement.admit(invite(FIRST.inc())), "there is no such door")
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
        for (before in listOf("Your code ", "code ", "Door 7 code ", "code-", "Your code: ", "")) {
            assertEquals(code.shown, Invitation.find("$before${code.shown} from Asha")?.shown, before)
        }
        for (between in listOf(" - ", "\u2014", " \u2013 ", " ", "")) {
            assertEquals(code.shown, Invitation.find("code ${code.shown.replace("-", between)}.")?.shown, between)
        }
        assertNull(Invitation.find("$message ${invite(FIRST).shown}"))
        assertNull(Invitation.find("Tomorrow then. Call me on 0000000000 or write 1234 5678."))
        assertEquals("Invitation(door=99)", code.toString())
    }

    /**
     * This value was worked out by another program from the same signs. If it ever changes, every invited player stands
     * before a closed door in the next build.
     */
    @Test
    fun theSameInvitationGivesTheSameKeyForEver() {
        val signs = ByteArray(Invitation.RANDOM_BYTES) { it.toByte() }
        val mark = BuildMark.create(signs)
        assertEquals("0101-2345-6789-ABCP", Invitation.create(FIRST, signs).shown)
        val key = Invitation.create(FIRST, signs).keyFor(DoorPlace(title, FIRST, mark))
        assertEquals("9d83786b17905fb64e41e212a0c510d73f6935c1eeefa88f39f4a3fc1c05bb57", key.toHexString())
    }

    @Test
    fun aStatementComesBackAndABrokenOneDoesNot() {
        val statement =
            listOf(wrap(invite(FIRST), place(FIRST))).let { doors ->
                SealStatement(title, FIRST, "0".repeat(HASH), "1".repeat(HASH), listOf("s1/e01"), "hi", doors)
            }
        assertEquals(statement, SealStatement.read(statement.encode()))
        assertNull(SealStatement.read(statement.copy(doors = statement.doors + statement.doors).encode()))
        val door = statement.doors.single()
        for (bad in listOf(
            door.copy(number = FIRST.dec()),
            door.copy(number = LAST_DOOR.inc()),
            door.copy(mark = "nobody"),
        )) {
            assertNull(SealStatement.read(statement.copy(doors = listOf(bad)).encode()), bad.toString())
        }
        assertNull(SealStatement.read(statement.copy(episodes = listOf("s1/e01", "s1/e01")).encode()))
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
