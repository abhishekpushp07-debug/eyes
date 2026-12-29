package studio.script.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import studio.kernel.ContactId

class IdentityTest {
    private val admin = ContactId("admin")
    private val other = ContactId("another")
    private val first = NumberId("7•• 12")
    private val second = NumberId("8•• 12")
    private val member = Identity(first, "Member", false)
    private val people = mapOf(admin to member, other to Identity(second))

    @Test
    fun onlyDeclaredShortFormAndFullNumberReachTheSameMember() {
        val index = NumberDirectory.build(people, mapOf(admin to listOf("7…12")))!!
        assertEquals(admin, index.resolve("7…12"))
        assertNull(index.resolve(NumberId("7…12")))
        assertEquals(admin, index.resolve(first))
        assertEquals(other, index.resolve(second))
        assertNotEquals(first, second)
        assertNull(index.resolve("12"))
        assertNull(index.resolve("7••12"))
        assertNull(index.resolve("700 12"))
    }

    @Test
    fun aliasAndNumberCollisionsRejectEitherInsertionOrder() {
        for (order in listOf(people, people.entries.reversed().associate { it.toPair() })) {
            assertNull(NumberDirectory.build(order, mapOf(other to listOf(first.masked))))
            assertNull(NumberDirectory.build(order, mapOf(other to listOf("x"), admin to listOf("x"))))
        }
        assertNull(NumberDirectory.build(people + (other to member), emptyMap()))
    }

    @Test
    fun privateDisplayUsesTheProfileAndOnlyGroupsShowTheUnsavedName() {
        assertEquals("+0 7•• 12", member.label(false, "~ ") { "+0 " + it.masked })
        assertEquals("~ Member", member.label(true, "~ ") { error("unexpected number") })
        assertEquals("Member", member.copy(saved = true).label(false, "~ ") { error("unexpected number") })
        assertNull(member.copy(number = null).label(false, "~ ") { it.masked })
    }

    @Test
    fun noOrphanOrBlankTokens() {
        assertNull(NumberDirectory.build(emptyMap(), mapOf(admin to listOf("alias"))))
        assertNull(NumberDirectory.build(people, mapOf(admin to listOf(" "))))
        assertNull(NumberDirectory.build(mapOf(admin to Identity(NumberId(""))), emptyMap()))
    }

    @Test
    fun castSpeakerGroupAndPrivateNumberShareOneKey() {
        val contacts = listOf(Contact(admin, "Member", listOf("7…12")), Contact(other, "Peer"))
        val index = NumberDirectory.fromCast(contacts, mapOf(admin to member))!!
        assertEquals(admin, index.resolve("Member"))
        assertEquals(admin, index.resolve("7…12"))
        assertEquals(admin, index.resolve(first.masked))
        assertEquals(admin, index.resolve(first))
        assertEquals(other, index.resolve("Peer"))
        assertNull(index.resolve("12"))
        assertNull(index.resolve(NumberId("7…12")))
    }

    @Test
    fun unnumberedSpeakersCannotBeShadowedByMaskedNumbers() {
        val owner = Contact(admin, "Member")
        for (peer in listOf(Contact(other, first.masked), Contact(other, "Peer", listOf(first.masked)))) {
            assertNull(NumberDirectory.fromCast(listOf(owner, peer), mapOf(admin to member)))
        }
        assertNull(NumberDirectory.fromCast(listOf(owner), people))
        assertNull(NumberDirectory.fromCast(listOf(owner, owner), mapOf(admin to member)))
    }
}
