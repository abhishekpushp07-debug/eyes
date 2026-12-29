package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class StoryTablesTest {
    private fun holds(raw: String): FlagExpr = checkNotNull(FlagExpr.parse(raw).getOrNull())

    private fun flags(vararg names: String) = names.mapTo(mutableSetOf(), ::FlagId)

    private val endings =
        EndingTable(
            after = 3,
            endings =
                listOf(
                    EndingTable.Ending("open", "The open door", listOf(holds("A-B"), holds("C")), epilogue = 4),
                    EndingTable.Ending("shut", "The shut door", listOf(holds("-A-C"))),
                ),
        )

    @Test
    fun oneRoadHasOneEnding() {
        assertEquals("open", endings.of(flags("A"))?.id)
        assertEquals("open", endings.of(flags("A", "B", "C"))?.id)
        assertEquals("shut", endings.of(flags("B"))?.id)
        assertEquals(flags("A", "B", "C"), endings.flags)
    }

    @Test
    fun anUnsoundTableNamesNoEnding() {
        assertNull(endings.of(flags("A", "B")), "no row holds")
        val twice = EndingTable(3, endings.endings + EndingTable.Ending("both", "Both", listOf(holds("A"))))
        assertEquals(listOf("open", "both"), twice.matching(flags("A")).map { it.id })
        assertNull(twice.of(flags("A")), "two rows hold")
    }

    @Test
    fun tablesReturnFromTheirOwnJson() {
        val promise =
            Threads.Promise(
                "key",
                "I will bring the key",
                listOf(Mark.Reached(1, 40)),
                listOf(Mark.Holds(holds("K"))),
            )
        val seal = CaseTable.Seal("first", 7, listOf(Mark.Reached(4, 12)))
        val section = Credits.Section("Voices", listOf(Credits.Line("One", "Two", "Three"), Credits.Line("Four")))
        roundTrip(EndingTable.serializer(), endings)
        roundTrip(Threads.serializer(), Threads(listOf(promise)))
        roundTrip(CaseTable.serializer(), CaseTable(listOf(seal)))
        roundTrip(Credits.serializer(), Credits(listOf(section)))
    }

    @Test
    fun anOmittedEpilogueAndRightsLineTakeNoRoom() {
        val shut = json(EndingTable.serializer(), endings).getValue("endings").toString()
        assertEquals(1, Regex("epilogue").findAll(shut).count())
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
}
