package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class CastTest {
    private val player = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    private val guest = Contact(ContactId("guest"), "Guest", aliases = listOf("G"))

    @Test
    fun resolvesTheMeasuredOfficerAliasAndDisplayName() {
        val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures/golden").toFile()
        val table =
            fixtures
                .listFiles()
                .orEmpty()
                .map { it.resolve("cast-measured.tsv") }
                .first { it.isFile }
        val rows = table.readLines()
        val name = rows.single { it.startsWith("thread\tInsp. ") }.substringAfter('\t').substringBefore('\t')
        val alias =
            rows
                .first { it.startsWith("speaker\t") && it.substringAfterLast('\t').startsWith(name) }
                .substringAfter('\t')
                .substringBefore('\t')
        val aliases = mutableListOf(alias)
        val officer = Contact(ContactId("officer"), name, aliases)
        aliases.clear()
        val cast = Cast(listOf(player, officer))
        val decoded = Json.decodeFromString(Cast.serializer(), Json.encodeToString(Cast.serializer(), cast))
        assertEquals(cast, decoded.validate().getOrNull())
        assertEquals(officer, decoded.resolve(alias))
        assertEquals(officer, decoded.resolve(name))
        assertNull(decoded.resolve("missing"))
    }

    @Test
    fun onlyGroupEventsPermitInformalNamesAndMaskedPrefixes() {
        val jo = Contact(ContactId("host"), "Jo Hall", aliases = listOf("~Host"))
        val phone = Contact(ContactId("number"), "+1 ••• 004", kind = ContactKind.UNKNOWN_NUMBER)
        val cast = Cast(listOf(player, guest, jo, phone))
        assertEquals(player, cast.groupContact(" You "))
        assertEquals(player, cast.groupContact("you"))
        assertEquals(guest, cast.groupContact(" G "))
        assertEquals(jo, cast.groupContact("Jo"))
        assertEquals(jo, cast.groupContact("host"))
        assertEquals(jo, cast.groupContact("+91 ••••• ••001 ~Host"))
        assertEquals(jo, cast.groupContact("+1 *** 004 Jo Hall"))
        assertEquals(phone, cast.groupContact(phone.name))
        assertNull(cast.groupContact("+1 123 004 Jo Hall"))
        assertNull(cast.groupContact("Missing"))
        assertNull(cast.resolve("Jo"))
        assertNull(cast.resolve("you"))
        val other = Contact(ContactId("second"), "Jo Reed")
        val both = Cast(cast.contacts + other)
        assertNull(both.groupContact("Jo"))
        assertEquals(jo, both.groupContact("Jo Hall"))
    }

    @Test
    fun requiresExactlyOnePlayerAndNonemptyNames() {
        val other = Contact(ContactId("other"), "Other", kind = ContactKind.ME)
        assertError(ProblemCode.SEMANTIC_CAST_ME, player, other)
        assertError(ProblemCode.SEMANTIC_CAST_ME, guest)
        assertError(ProblemCode.SEMANTIC_CONTACT_NAME, player, Contact(ContactId("other"), " "))
    }

    @Test
    fun rejectsCollidingSpeakerTokens() {
        assertError(
            ProblemCode.SEMANTIC_DUPLICATE_ALIAS,
            player,
            guest,
            Contact(ContactId("other"), "Other", listOf("G")),
        )
        assertError(
            ProblemCode.SEMANTIC_DUPLICATE_ALIAS,
            player,
            Contact(ContactId("other"), "Other", listOf(player.name)),
        )
    }

    @Test
    fun rejectsInvalidTypingProfiles() {
        val other = Contact(ContactId("other"), "Other", typing = TypingProfile(cps = Double.NaN))
        assertError(ProblemCode.SEMANTIC_TYPING_RANGE, player, other)
    }

    private fun assertError(
        expected: ProblemCode,
        vararg contacts: Contact,
    ) {
        assertEquals(
            expected,
            Cast(contacts.toList())
                .validate()
                .problemsOrEmpty()
                .single()
                .code,
        )
    }
}
