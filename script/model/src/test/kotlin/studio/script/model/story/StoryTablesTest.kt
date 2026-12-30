package studio.script.model.story

import kotlinx.serialization.KSerializer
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

    /** Also where a file is written with all its defaults, as the hash of a pack is. */
    @Test
    fun whatIsNotGivenTakesNoRoom() {
        val all = Json { encodeDefaults = true }

        fun <T> keys(
            serializer: KSerializer<T>,
            value: T,
        ) = all.encodeToJsonElement(serializer, value).jsonObject.keys
        assertEquals(setOf("name"), keys(Credits.Line.serializer(), Credits.Line("Four")))
        assertEquals(setOf("id"), keys(Threads.Promise.serializer(), Threads.Promise("key")))
        val closed = Threads.Promise("key", closes = listOf(Mark.Reached(FINALE, OP)))
        assertEquals(setOf("id", "closes"), keys(Threads.Promise.serializer(), closed))
    }

    private fun <T> json(
        serializer: KSerializer<T>,
        value: T,
    ): JsonObject = Json.encodeToJsonElement(serializer, value).jsonObject

    private fun <T> roundTrip(
        serializer: KSerializer<T>,
        value: T,
    ) = assertEquals(value, Json.decodeFromJsonElement(serializer, json(serializer, value)))

    private companion object {
        const val FINALE = 3
        const val OP = 40
        const val QUESTION = 7
    }
}
