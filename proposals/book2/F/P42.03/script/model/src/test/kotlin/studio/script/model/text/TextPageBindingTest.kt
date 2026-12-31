package studio.script.model.text

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PackHeader
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackEnvelope

class TextPageBindingTest {
    private val slots = mapOf("row/1" to "a", "row/2" to "b")

    @Test fun exchangingKeysChangesBindingButChangingIterationOrderDoesNot() {
        val original = textPageBinding("en", slots, null)
        assertEquals(original, textPageBinding("en", slots.toList().reversed().toMap(), null))
        val swapped = mapOf("row/1" to "b", "row/2" to "a")
        assertEquals(slots.values.toSet(), swapped.values.toSet())
        assertNotEquals(original, textPageBinding("en", swapped, null))
    }

    @Test fun fallbackIsBoundToSupplierAndExactOriginalMember() {
        fun member(text: String) = PackEnvelope.hash(PackEnvelope.encode(text.encodeToByteArray()))
        val parent = member("a\u0301")
        val current = textPageBinding("en", slots, parent)
        assertNotEquals(current, textPageBinding("hi-Latn", slots, parent))
        assertNotEquals(current, textPageBinding("en", slots, member("\u00e1")))
        assertNotEquals(current, textPageBinding("en", slots, null))
    }

    @Test fun oldTranslationWithIdenticalOriginalChangesEdition() {
        fun member(value: String) = PackEnvelope.hash(PackEnvelope.encode(value.encodeToByteArray()))
        val hashes = mapOf("en" to member("one"), "hi" to member("एक"), "fr" to member("un"))
        val approved = textIndexHash("en", slots, hashes)
        val old = hashes + ("hi" to member("एक बार"))
        assertEquals(textPageBinding("en", slots, hashes["en"]), textPageBinding("en", slots, old["en"]))
        assertNotEquals(approved, textIndexHash("en", slots, old))
        assertEquals(approved, textIndexHash("en", slots, hashes.toList().reversed().toMap()))
    }

    @Test fun removingOrRelabellingMembersChangesEdition() {
        val members = mapOf("en" to "a", "hi" to "b", "fr" to "c")
        val approved = textIndexHash("en", slots, members)
        assertNotEquals(approved, textIndexHash("en", slots, members - "hi"))
        assertNotEquals(approved, textIndexHash("en", slots, members + mapOf("hi" to "c", "fr" to "b")))
        assertNotEquals(approved, textIndexHash("fr", slots, members))
        assertNotEquals(approved, textIndexHash("en", slots + ("row/1" to "c"), members))
    }

    @Test fun legacyEpisodeNeedsNoTextSection() {
        val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "One", StoryDate(2001, 1, 1), "Test")
        val codec = PackCodec.V1
        val bytes = codec.encode(EpisodePack(header, emptyList()))
        val before = bytes.copyOf()
        val decoded = assertNotNull(codec.decode(bytes).getOrNull())
        assertContentEquals(before, bytes)
        assertContentEquals(before, codec.encode(decoded))
    }
}
