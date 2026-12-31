package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.ui.phone.scene.SpokenLine
import studio.ui.phone.scene.SpokenLine.Part
import studio.ui.phone.scene.SpokenLine.Role
import studio.ui.phone.scene.SpokenLine.Surface

internal class SpokenLineTest {
    private val guest = ContactId("guest")
    private val quote = "  a · e\u0301  "

    @Test fun changingLanguageRebindsOnlyTheNameAndKeepsTheWriterText() {
        for (surface in Surface.entries) {
            for (name in listOf("Guest", "Invitée")) {
                val line = SpokenLine.heard(surface, guest, quote, " aside ") { id ->
                    assertEquals(guest, id)
                    name
                }
                assertEquals(surface, line.surface)
                assertEquals(
                    listOf(
                        Part(Role.SPEAKER_LABEL, name),
                        Part(Role.UPRIGHT_BODY, quote),
                        Part(Role.SERIF_ITALIC, " aside "),
                    ),
                    line.parts,
                )
            }
        }
    }

    @Test fun playerUsesTheSuppliedLexiconAndHasNoEmptyTail() {
        val speech = SpokenLine.player("Vous", quote)
        assertEquals(Surface.SCENE, speech.surface)
        assertEquals(listOf(Part(Role.SPEAKER_LABEL, "Vous"), Part(Role.UPRIGHT_BODY, quote)), speech.parts)
        assertEquals(Part(Role.SERIF_ITALIC, "aside"), SpokenLine.player("You", "", "aside").parts.last())
    }

    @Test fun absentNameNeverShowsAnInternalIdAndAnEmptyQuoteStaysOneBeat() {
        for (missing in listOf(null, "", " ")) {
            val speech = SpokenLine.heard(Surface.NARRATION_CARD, guest, "", "aside") { missing }
            assertEquals(listOf(Part(Role.UPRIGHT_BODY, ""), Part(Role.SERIF_ITALIC, "aside")), speech.parts)
        }
    }

    @Test fun strictCastMissKeepsTheBeatUntilTheCurrentNameIsAvailable() {
        val self = Contact(ContactId("self"), "Self", kind = ContactKind.ME)
        val missing = Cast(listOf(self), emptyList())
        val current = Cast(listOf(self, Contact(guest, "Invitée")), emptyList())
        val body = listOf(Part(Role.UPRIGHT_BODY, quote), Part(Role.SERIF_ITALIC, " aside "))
        for (surface in Surface.entries) {
            fun bind(cast: Cast) = SpokenLine.heard(surface, guest, quote, " aside ") { speaker ->
                cast.contacts.single { it.id == speaker }.name
            }
            val unlabeled = bind(missing)
            assertEquals(surface, unlabeled.surface)
            assertEquals(body, unlabeled.parts)
            assertEquals(listOf(Part(Role.SPEAKER_LABEL, "Invitée")) + body, bind(current).parts)
            assertEquals(body, unlabeled.parts)
        }
        assertFailsWith<IllegalStateException> {
            SpokenLine.heard(Surface.SCENE, guest, quote, "") { error("invalid host state") }
        }
    }

    @Test fun currentCastKeepsSpeechRolesThroughLossAndRecovery() {
        val self = Contact(ContactId("self"), "Self", kind = ContactKind.ME)
        val initial = Cast(listOf(Contact(guest, "Guest"), self))
        val missing = Cast(listOf(self))
        val restored = Cast(listOf(self, Contact(guest, "Invitée")))
        val body = listOf(Part(Role.UPRIGHT_BODY, quote), Part(Role.SERIF_ITALIC, " aside "))
        for (surface in listOf(Surface.SCENE, Surface.NARRATION_CARD)) {
            val labels = mutableListOf<String>()
            fun bind(cast: Cast) = SpokenLine.heardFromCast(
                surface, guest, quote, " aside ", cast.contacts, Contact::id,
            ) { contact ->
                labels += contact.name
                contact.name
            }.also { assertEquals(surface, it.surface) }

            val before = bind(initial)
            val absent = bind(missing)
            val after = bind(restored)
            assertEquals(listOf("Guest", "Invitée"), labels)
            assertEquals(listOf(Part(Role.SPEAKER_LABEL, "Guest")) + body, before.parts)
            assertEquals(body, absent.parts)
            assertEquals(listOf(Part(Role.SPEAKER_LABEL, "Invitée")) + body, after.parts)
        }
    }

    @Test fun duplicateSpeakerAndNestedLookupFailureAreNotContactMisses() {
        val self = Contact(ContactId("self"), "Self", kind = ContactKind.ME)
        val bound = Contact(guest, "Guest")
        val labels = Cast(listOf(self))
        fun bind(cast: Cast, name: (Contact) -> String?) =
            SpokenLine.heardFromCast(Surface.SCENE, guest, quote, "", cast.contacts, Contact::id, name)

        assertFailsWith<IllegalArgumentException> {
            bind(Cast(listOf(self, bound, Contact(guest, "Other")))) { error("Ambiguous speaker") }
        }
        var lookups = 0
        assertFailsWith<NoSuchElementException> {
            bind(Cast(listOf(self, bound))) { contact ->
                assertSame(bound, contact)
                lookups++
                labels.contacts.single { it.id == contact.id }.name
            }
        }
        assertEquals(1, lookups)
    }
}
