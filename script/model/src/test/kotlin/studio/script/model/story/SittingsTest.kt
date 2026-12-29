package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SittingsTest {
    private val nell = ContactId("nell")
    private val clock = checkNotNull(StoryClock.parse("06:00").getOrNull())
    private val morning = StoryInstant(checkNotNull(StoryDate.parse("29 Feb 2028").getOrNull()), clock)
    private val nextMorning = StoryInstant(checkNotNull(StoryDate.parse("1 Mar 2028").getOrNull()), clock)
    private val sitting =
        Sitting(
            name = "First sitting",
            kind = Sitting.Kind.HEARING,
            from = OPENS,
            until = ENDS,
            seats =
                listOf(
                    Sitting.Seat(ContactId("kit"), "Chair", Sitting.Side.BENCH),
                    Sitting.Seat(nell, "Witness", Sitting.Side.THEIRS, mark = "P-"),
                ),
            moves =
                listOf(
                    Sitting.Move(FIRST, Sitting.MoveKind.CHAIN, voices = PAIR),
                    Sitting.Move(
                        ask = SECOND,
                        kind = Sitting.MoveKind.OBJECTION,
                        strikes = listOf(FIRST),
                        answers = listOf(Sitting.Answer(SECOND, nell, Target.File(AssetId("receipt")))),
                    ),
                ),
            degrees =
                listOf(
                    Sitting.Degree("won", "The claim stands.", FlagExpr.parse("SHOWN-LATE").getOrNull()),
                    Sitting.Degree("open", "Put off."),
                ),
            floors = listOf(Sitting.Floor(OPENS, nell)),
            custody =
                Sitting.Custody(
                    nell,
                    morning,
                    nextMorning,
                ),
            voices = mapOf("P01" to "kit"),
        )

    private fun encoded(value: Sitting) = Json.encodeToJsonElement(Sitting.serializer(), value)

    @Test
    fun aSittingComesBackFromItsTableUnchanged() {
        val tables = mapOf(Sittings.TABLE to JsonObject(mapOf("first" to encoded(sitting))))
        assertEquals(mapOf("first" to sitting), Sittings.read(tables))
    }

    @Test
    fun aPlainSittingWritesOnlyWhatItHas() {
        val plain = sitting.copy(floors = emptyList(), custody = null, voices = emptyMap())
        val expected = setOf("name", "kind", "from", "until", "seats", "moves", "degrees")
        assertEquals(expected, encoded(plain).jsonObject.keys)
    }

    @Test
    fun oneUnreadableRecordNeverHidesTheOthers() {
        val broken = JsonObject(mapOf("from" to JsonPrimitive("start")))
        val table = JsonObject(mapOf("broken" to broken, "first" to encoded(sitting)))
        assertEquals(setOf("first"), Sittings.read(mapOf(Sittings.TABLE to table)).keys)
    }

    private companion object {
        const val OPENS = 2
        const val ENDS = 20
        const val FIRST = 0
        const val SECOND = 1
        const val PAIR = 2
    }
}
