package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.script.compiler.read.ManifestReader
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TareekhCastTest {
    @Test
    fun resolvesAllSixGoldenParses() {
        val cast = load()
        val speakers = mutableListOf<String>()
        val headers = mutableListOf<String>()
        for (episode in FIRST..LAST) {
            val text = Fixtures.read("titles/_fixtures/golden/tareekh/e$episode.items.json")
            val items =
                Json
                    .parseToJsonElement(text)
                    .jsonObject
                    .getValue("items")
                    .jsonArray
            for (item in items) {
                val row = item.jsonObject
                when (row.getValue("t").jsonPrimitive.content) {
                    "msg" -> speakers.add(row.getValue("who").jsonPrimitive.content)
                    "thread" -> headers.add(row.getValue("name").jsonPrimitive.content)
                }
                row["thread"]?.jsonPrimitive?.contentOrNull?.let { assertNotNull(cast.thread(it)) }
            }
        }
        assertEquals(MESSAGES, speakers.size)
        assertEquals(HEADERS, headers.size)
        assertEquals(SPEAKERS, speakers.distinct().size)
        assertEquals(cast.threads.map { it.written }.toSet(), headers.toSet())
        for (token in speakers) assertNotNull(cast.resolve(token), token)
        for (header in headers) assertNotNull(cast.thread(header), header)
    }

    @Test
    fun measuredThreadKindsAndExistingConversations() {
        val cast = load()
        assertEquals(CONTACTS, cast.contacts.size)
        assertEquals(
            mapOf(
                ThreadKind.CHAT to CHATS,
                ThreadKind.GROUP to GROUPS,
                ThreadKind.UNKNOWN_NUMBER to FIRST,
                ThreadKind.APP to FIRST,
            ),
            cast.threads.groupingBy { it.kind }.eachCount(),
        )
        assertEquals(
            setOf("Yash Bhatia", "GROUP · Mirchandani Sangeet: Vendors"),
            cast.threads
                .filter { it.preexisting }
                .map { it.written }
                .toSet(),
        )
        assertEquals(ContactKind.ME, cast.resolve("ME")?.kind)
        assertEquals(ContactKind.UNKNOWN_NUMBER, cast.resolve("+91 ••001")?.kind)
        assertEquals("Insp. Meera Kamat", cast.resolve("Meera")?.name)
        assertTrue(cast.contacts.all { it.brushOffs.isEmpty() && it.exhausted == null })
    }

    @Test
    fun differentTypingProfilesAndSilentSystemPosts() {
        val cast = load()
        val officer = assertNotNull(cast.resolve("Meera")).typing
        val friend = assertNotNull(cast.resolve("Jay")).typing
        val mother = assertNotNull(cast.resolve("Maa")).typing
        val admin = assertNotNull(cast.resolve("~Khata"))
        assertEquals(NO_HESITATION, officer.hesitationChance)
        assertTrue(officer.cps > mother.cps && officer.cps > friend.cps)
        assertEquals(ContactKind.SYSTEM, admin.kind)
        assertFalse(admin.typing.indicator)
    }

    private fun load(): Cast {
        val result = ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh"))
        assertEquals(emptyList(), result.problemsOrEmpty())
        return assertNotNull(result.getOrNull()).cast
    }

    private companion object {
        const val FIRST = 1
        const val LAST = 6
        const val MESSAGES = 474
        const val HEADERS = 152
        const val SPEAKERS = 26
        const val CONTACTS = 27
        const val CHATS = 21
        const val GROUPS = 3
        const val NO_HESITATION = 0.0
    }
}
