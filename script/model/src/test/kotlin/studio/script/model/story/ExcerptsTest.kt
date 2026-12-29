package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class ExcerptsTest {
    private val book = Excerpt(AssetId("book"), 340, mapOf("North  Gate" to 214, "insulin" to 0))

    @Test
    fun theTableRoundTripsAndADamagedOneReadsAsAbsent() {
        val pack = Excerpts.TABLE.encode(Excerpts(listOf(book)))
        assertEquals(pack, Excerpts.TABLE.encode(assertNotNull(Excerpts.TABLE.decode(pack))))
        assertNull(Excerpts.TABLE.decode(JsonObject(mapOf("paper" to JsonPrimitive("x")))))
    }

    @Test
    fun aWordIsKnownInEveryWritingOfItAndUnknownIsNotNone() {
        assertEquals(214, book.count("North Gate"))
        assertEquals(0, book.count("INSULIN"))
        assertNull(book.count("gate"))
        assertEquals(book, Excerpts(listOf(book)).of(AssetId("book")))
        assertNull(Excerpts(listOf(book)).of(AssetId("other")))
    }

    @Test
    fun aPackCountsTheSameAndHoldsNoWord() {
        val family = book.copy(counts = mapOf("पिता" to 4, "पति" to 0, "North Gate" to 2))
        val pack = Excerpts.TABLE.encode(Excerpts(listOf(family, family.copy(file = AssetId("letter")))))
        for (
        word in family.counts.keys +
            listOf(
                "north",
                "gate",
            )
        ) {
            assertFalse(word in pack.toString().lowercase(), word)
        }
        val (packed, letter) = assertNotNull(Excerpts.TABLE.decode(pack)).paper
        assertEquals(listOf(4, 0, 2, null), listOf("पिता", "पति", "north  GATE", "gate").map(packed::count))
        assertEquals(
            emptySet(),
            packed.counts.keys intersect letter.counts.keys,
            "One word looks different in every paper",
        )
    }

    @Test
    fun whatCannotStandIsRefused() {
        assertFailsWith<IllegalArgumentException> { book.copy(pages = 0) }
        assertFailsWith<IllegalArgumentException> { book.copy(counts = mapOf(" " to 1)) }
        assertFailsWith<IllegalArgumentException> { book.copy(counts = mapOf("gate" to -1)) }
    }
}
