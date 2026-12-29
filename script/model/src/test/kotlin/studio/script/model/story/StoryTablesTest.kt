package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import studio.kernel.FlagExpr
import kotlin.test.assertEquals

internal class StoryTablesTest {
    private fun holds(raw: String): FlagExpr = checkNotNull(FlagExpr.parse(raw).getOrNull())

    @Test
    fun tablesReturnFromTheirOwnJson() {
        val promise =
            Threads.Promise(
                "key",
                "I will bring the key",
                listOf(Mark.Reached(FINALE, OP)),
                listOf(Mark.Holds(holds("K"))),
            )
        val seal = CaseTable.Seal("first", QUESTION, listOf(Mark.Reached(FINALE, OP)))
        val section = Credits.Section("Voices", listOf(Credits.Line("One", "Two", "Three"), Credits.Line("Four")))
        roundTrip(Threads.serializer(), Threads(listOf(promise)))
        roundTrip(CaseTable.serializer(), CaseTable(listOf(seal)))
        roundTrip(Credits.serializer(), Credits(listOf(section)))
    }

    @Test
    fun anOmittedRightsLineTakesNoRoom() {
        val line = json(Credits.Line.serializer(), Credits.Line("Four"))
        assertEquals(setOf("name"), line.keys)
    }

    private fun <T> json(
        serializer: kotlinx.serialization.KSerializer<T>,
        value: T,
    ): JsonObject = Json.encodeToJsonElement(serializer, value).jsonObject

    private fun <T> roundTrip(
        serializer: kotlinx.serialization.KSerializer<T>,
        value: T,
    ) = assertEquals(value, Json.decodeFromJsonElement(serializer, json(serializer, value)))

    private companion object {
        const val FINALE = 3
        const val OP = 40
        const val QUESTION = 7
    }
}
