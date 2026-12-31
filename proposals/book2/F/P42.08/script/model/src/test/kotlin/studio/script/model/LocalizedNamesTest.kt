package studio.script.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.script.model.text.NameIndex
import studio.script.model.text.textIndexHash

class LocalizedNamesTest {
    private val first = "PERSON.v1.${"a".repeat(64)}.1"
    private val second = first.dropLast(1) + "2"
    private val app = first.replace("PERSON", "APP")
    private val slots = linkedMapOf("shared/person/a" to first, "shared/person/b" to second, "shared/app/a" to app)
    private val hashes = mapOf("en" to "original", "hi" to "translation")
    private val approved = textIndexHash("en", slots, hashes)

    @Test fun equalNamesDoNotMakeTwoContactKeysInterchangeable() {
        val index = assertNotNull(NameIndex.verified("en", slots.toList().reversed().toMap(), hashes, approved))
        assertFalse(index.accepts(ContactId("a"), second))
        assertFalse(index.accepts(ContactId("b"), first))
        assertTrue(index.accepts(ContactId("a"), first))
        assertTrue(index.accepts(ContactId("b"), second))
    }

    @Test fun identicalIdsRemainTypedAndUnknownIdsFailClosed() {
        val index = assertNotNull(NameIndex.verified("en", slots, hashes, approved))
        assertTrue(index.accepts(AppId("a"), app))
        assertFalse(index.accepts(ContactId("a"), app))
        assertFalse(index.accepts(AppId("a"), first))
        assertFalse(index.accepts(ContactId("c"), first))
    }

    @Test fun replacementAndMutationCannotTransferOwnership() {
        val index = assertNotNull(NameIndex.verified("en", slots, hashes, approved))
        slots["shared/person/a"] = second
        slots["shared/person/b"] = first
        assertNull(NameIndex.verified("en", slots, hashes, approved))
        assertTrue(index.accepts(ContactId("a"), first))
        assertFalse(index.accepts(ContactId("a"), second))
    }

    @Test fun evenPinnedDuplicatesAndWrongNamespacesFail() {
        slots["shared/person/b"] = first
        assertNull(NameIndex.verified("en", slots, hashes, textIndexHash("en", slots, hashes)))
        slots["shared/person/b"] = "UNKNOWN.v1.1"
        val pin = textIndexHash("en", slots, hashes)
        val index = assertNotNull(NameIndex.verified("en", slots, hashes, pin))
        assertFalse(index.accepts(ContactId("b"), slots.getValue("shared/person/b")))
    }

    @Test fun changingOnlyTheSupplierMemberInvalidatesTheIndex() {
        assertNull(NameIndex.verified("en", slots, hashes + ("hi" to "replacement"), approved))
    }
}
