package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class ExcerptsTest {
    private val book = Excerpt(AssetId("book"), 340, mapOf("north gate" to 214, "insulin" to 0))

    @Test
    fun theTableRoundTripsAndADamagedOneReadsAsAbsent() {
        val table = Excerpts(listOf(book))
        assertEquals(table, Excerpts.TABLE.decode(Excerpts.TABLE.encode(table)))
        assertNull(Excerpts.TABLE.decode(JsonObject(mapOf("papers" to JsonPrimitive("x")))))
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
        assertEquals(emptyList(), Excerpts(listOf(book)).problems())
        val wrong =
            Excerpts(
                listOf(
                    book,
                    book.copy(pages = 0, counts = emptyMap()),
                    Excerpt(AssetId("log"), 2, mapOf("" to 1, "North" to 1, "gate" to -1)),
                ),
            )
        val texts = wrong.problems().map { it.message }
        assertEquals(5, texts.size, texts.toString())
        assertEquals(5, texts.toSet().size)
    }
}
