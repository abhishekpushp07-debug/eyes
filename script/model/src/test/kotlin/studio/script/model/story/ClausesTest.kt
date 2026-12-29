package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import studio.kernel.AssetId
import studio.kernel.ContactId
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ClausesTest {
    private val form =
        Statement(
            ask = ASK,
            kind = Statement.Kind.STATEMENT,
            clauses =
                listOf(
                    Clause("late", "I came after closing.", slot = "when", says = listOf("time")),
                    Clause("took", "I took the parcel.", says = listOf("deed")),
                ),
            rules = listOf(ClauseRule.Needs("deed", "It must say what you did.")),
            paper = Statement.Paper(AssetId("form"), "Statement", ContactId("nell")),
            pen = true,
        )

    private fun encoded(statement: Statement) = Json.encodeToJsonElement(Statement.serializer(), statement)

    @Test
    fun aStatementComesBackFromItsTableUnchanged() {
        val tables = mapOf(Clauses.TABLE to JsonObject(mapOf("first" to encoded(form))))
        assertEquals(mapOf("first" to form), Clauses.read(tables))
    }

    @Test
    fun whatTheWriterDidNotSayIsNotWritten() {
        val short = Statement(ASK, Statement.Kind.REPLY, listOf(Clause("no", "No")), words = PAIR)
        assertEquals(setOf("ask", "kind", "clauses", "words"), encoded(short).jsonObject.keys)
    }

    @Test
    fun oneUnreadableRecordNeverHidesTheOthers() {
        val broken = JsonObject(mapOf("ask" to JsonPrimitive("later")))
        val table = JsonObject(mapOf("broken" to broken, "first" to encoded(form)))
        assertEquals(setOf("first"), Clauses.read(mapOf(Clauses.TABLE to table)).keys)
        assertEquals(emptyMap(), Clauses.read(emptyMap()))
    }

    private companion object {
        const val ASK = 3
        const val PAIR = 2
    }
}
