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

    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), ASK, "", StoryDate(YEAR, ASK, ASK), "")

    private fun encoded(statement: Statement) = Json.encodeToJsonElement(Statement.serializer(), statement)

    @Test
    fun aStatementComesBackFromItsTableUnchanged() {
        val table = mapOf("first" to form)
        assertEquals(table, Clauses.TABLE.decode(Clauses.TABLE.encode(table)))
    }

    @Test
    fun whatTheWriterDidNotSayIsNotWritten() {
        val short = Statement(ASK, Statement.Kind.REPLY, listOf(Clause("no", "No")), words = PAIR)
        assertEquals(setOf("ask", "kind", "clauses", "words"), encoded(short).jsonObject.keys)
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

    /** A paper is what he signed. Whoever wants other words there gives them another id and keeps the old ones as retired. */
    @Test
    fun whatSomebodyMayHaveSignedKeepsItsWords() {
        fun changed(edit: (Statement) -> Statement?) =
            mapOf("first" to form).rewritten(listOfNotNull(edit(form)).associateBy { "first" })

        fun clauses(edit: (Clause) -> Clause?) = changed { it.copy(clauses = it.clauses.mapNotNull(edit)) }
        val paper = checkNotNull(form.paper)
        assertEquals(
            emptyList(),
            changed { it.copy(rules = emptyList(), clauses = it.clauses + Clause("more", "More.")) },
        )
        assertEquals(emptyList(), clauses { it.copy(says = emptyList(), retired = true) })
        assertEquals(
            listOf("first.late"),
            clauses {
                if (it.id ==
                    "late"
                ) {
                    it.copy(text = "I came before closing.")
                } else {
                    it
                }
            },
        )
        assertEquals(listOf("first.took"), clauses { clause -> clause.takeIf { it.id != "took" } })
        assertEquals(listOf("first.late"), clauses { it.copy(slot = null) })
        assertEquals(listOf("first"), changed { it.copy(paper = paper.copy(head = listOf("To the desk"))) })
        assertEquals(listOf("first"), changed { null })
        val reply = form.copy(kind = Statement.Kind.REPLY, paper = null)
        assertEquals(emptyList(), mapOf("first" to reply).rewritten(emptyMap()), "a message is no paper")
    }

    private companion object {
        const val ASK = 3
        const val PAIR = 2
        const val YEAR = 2028
    }
}
