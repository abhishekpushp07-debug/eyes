package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PackHeader
import studio.script.model.pack.StructureHash
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ClausesTest {
    private val place = StoryLine(SeasonId("s1"), ASK, ASK)
    private val form =
        Statement(
            at = place,
            kind = Statement.Kind.STATEMENT,
            clauses =
                listOf(
                    Clause("late", "I came after closing.", slot = "when", says = listOf("time")),
                    Clause("took", "I took the parcel.", says = listOf("deed")),
                ),
            rules = listOf(ClauseRule("It must say what you did.", needs = "deed")),
            paper = Statement.Paper(AssetId("form"), "Statement", ContactId("nell")),
            pen = true,
        )

    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), ASK, "", StoryDate(YEAR, ASK, ASK), "")

    private fun encoded(statement: Statement) = Json.encodeToJsonElement(Statement.serializer(), statement)

    @Test
    fun aStatementComesBackFromItsTableUnchanged() {
        val table = mapOf("first" to form)
        assertEquals(table, Clauses.TABLE.decode(Clauses.TABLE.encode(table)))
    }

    @Test
    fun whatTheWriterDidNotSayIsNotWritten() {
        val short = Statement(place, Statement.Kind.REPLY, listOf(Clause("no", "No")), words = PAIR)
        assertEquals(setOf("at", "kind", "clauses", "words"), encoded(short).jsonObject.keys)
    }

    /** Mending a letter of a sentence must not begin a running evening again. */
    @Test
    fun otherWordsLeaveASavedEveningAsItIs() {
        fun hash(statement: Statement): String {
            val raw = mapOf(Clauses.TABLE.name to Clauses.TABLE.encode(mapOf("first" to statement)))
            val (pictures, tables) = raw.toList().partition { Clauses.TABLE.picture }
            return StructureHash.of(EpisodePack(header, emptyList()).withTables(tables.toMap(), pictures.toMap()))
        }
        val mended = form.clauses.map { Clause(it.id, it.text + "!", it.slot, it.says) }
        assertEquals(hash(form), hash(form.copy(clauses = mended)))
        assertEquals(hash(form), hash(form.copy(rules = emptyList())))
    }

    private companion object {
        const val ASK = 3
        const val PAIR = 2
        const val YEAR = 2028
    }
}
