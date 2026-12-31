package studio.script.model

import java.text.Collator
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.text.NameIndex
import studio.script.model.text.sortedContacts
import studio.script.model.text.textIndexHash

class LocalizedNamesTest {
    private val first = "PERSON.v1.${"a".repeat(64)}.1"
    private val second = first.dropLast(1) + "2"
    private val app = first.replace("PERSON", "APP")
    private val slots = linkedMapOf("shared/person/a" to first, "shared/person/b" to second, "shared/app/a" to app)
    private val hashes = mapOf("en" to "original", "hi" to "translation")
    private val approved = textIndexHash("en", slots, hashes)

    @Test fun mixedLabelsUseTheSelectedLocaleAndKeepDistinctIdsOnTies() {
        val labels = linkedMapOf(
            ContactId("z") to "क", ContactId("b") to "Å", ContactId("y") to "क",
            ContactId("a") to "A\u030a", ContactId("c") to "Z", ContactId("d") to "अ",
        )
        for (input in listOf(labels, labels.toList().reversed().toMap())) {
            for (tag in listOf("hi", "hi-Latn", "en", "sv")) {
                val ids = sortedContacts(Locale.forLanguageTag(tag), input).map { it.value }
                val collator = Collator.getInstance(Locale.forLanguageTag(tag))
                val keys = ids.map { collator.getCollationKey(input.getValue(ContactId(it))) }
                assertEquals(keys.sorted(), keys)
                assertEquals(labels.size, ids.size)
                assertEquals(listOf("d", "y", "z"), ids.filter { it in setOf("d", "y", "z") })
                // Swedish sorts Å after Z. Canonically equivalent spellings tie by id.
                val latin = if (tag == "sv") listOf("c", "a", "b") else listOf("a", "b", "c")
                assertEquals(latin, ids.filter { it in latin })
            }
        }
    }

    @Test fun draftTablesCoverEveryEngineDefaultBeforeOverrides() {
        val defaults = Lexicons.defaults.snapshot()
        val slot = Regex("""\{[^{}]+\}""")
        fun slots(text: String) = slot.findAll(text).map { it.value }.sorted().toList()
        // Canonical draft rows only. Dots belong to the key, and only an escaped newline is used.
        val row = Regex("""^"([^"\\]+)" = \{ text = "((?:[^"\\]|\\n)+)", status = "draft" \}$""")
        for (locale in listOf("hi", "hi-Latn")) {
            val file = assertNotNull(javaClass.getResourceAsStream("/lexicon/$locale.toml"))
            val seen = mutableSetOf<String>()
            java.io.InputStreamReader(file, Charsets.UTF_8.newDecoder()).buffered().useLines { lines ->
                for (line in lines) {
                    assertTrue(line.none { it.code < 32 && it != '\t' || it.code == 127 }, locale)
                    val (key, value) = assertNotNull(row.matchEntire(line), locale).destructured
                    val where = "$locale/$key"
                    assertTrue(seen.add(key), where)
                    val original = assertNotNull(defaults[key], where)
                    val text = value.replace("\\n", "\n")
                    assertTrue(text.isNotBlank(), where)
                    assertTrue(slot.replace(text, "").none { it == '{' || it == '}' }, where)
                    assertEquals(slots(original), slots(text), where)
                    assertEquals(original.lines().size, text.lines().size, where)
                    if (key.startsWith("pacing.")) {
                        val items = text.split(',')
                        assertEquals(original.split(',').size, items.size, where)
                        assertTrue(items.none { it.isBlank() }, where)
                    }
                }
            }
            assertEquals(defaults.keys, seen, locale)
        }
    }

    @Test fun groupKeysBelongToOneThreadEvenWhenTitlesMatch() {
        val one = first.replace("PERSON", "GROUP")
        val two = second.replace("PERSON", "GROUP")
        slots["shared/group/a"] = one
        slots["shared/group/b"] = two
        val pin = textIndexHash("en", slots, hashes)
        val index = assertNotNull(NameIndex.verified("en", slots, hashes, pin))
        assertTrue(index.accepts(ThreadId("a"), one))
        assertTrue(index.accepts(ThreadId("b"), two))
        assertFalse(index.accepts(ThreadId("a"), two))
        assertFalse(index.accepts(ThreadId("b"), one))
        assertFalse(index.accepts(ThreadId("a"), first))
        assertFalse(index.accepts(ContactId("a"), one))
        assertFalse(index.accepts(ThreadId("absent"), one))
        slots["shared/group/a"] = two
        slots["shared/group/b"] = one
        assertNull(NameIndex.verified("en", slots, hashes, pin))
    }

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
