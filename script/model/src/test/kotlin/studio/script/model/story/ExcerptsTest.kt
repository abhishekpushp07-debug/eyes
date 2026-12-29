package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class ExcerptsTest {
    private val book = Excerpt(AssetId("book"), 340, mapOf("North  Gate" to 214, "insulin" to 0))

    @Test
    fun theTableRoundTripsAndADamagedOneReadsAsAbsent() {
        val table = Excerpts(listOf(book))
        assertEquals(table, Excerpts.TABLE.decode(Excerpts.TABLE.encode(table)))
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
    fun whatCannotStandIsRefused() {
        assertFailsWith<IllegalArgumentException> { book.copy(pages = 0) }
        assertFailsWith<IllegalArgumentException> { book.copy(counts = mapOf(" " to 1)) }
        assertFailsWith<IllegalArgumentException> { book.copy(counts = mapOf("gate" to -1)) }
    }
}
