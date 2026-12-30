package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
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
            from = line(OPENS),
            until = line(ENDS),
            seats =
                listOf(
                    Sitting.Seat(ContactId("kit"), "Chair", Sitting.Side.BENCH),
                    Sitting.Seat(nell, "Witness", Sitting.Side.THEIRS, mark = "P-"),
                ),
            moves =
                listOf(
                    Sitting.Move(line(FIRST), Sitting.MoveKind.CHAIN, voices = PAIR),
                    Sitting.Move(
                        at = line(SECOND),
                        kind = Sitting.MoveKind.OBJECTION,
                        strikes = listOf("Two"),
                        answers = listOf(Sitting.Answer("Let her", nell, Target.File(AssetId("receipt")))),
                    ),
                ),
            degrees =
                listOf(
                    Sitting.Degree("won", "The claim stands.", FlagExpr.parse("SHOWN-LATE").getOrNull()),
                    Sitting.Degree("open", "Put off."),
                ),
            floors = listOf(Sitting.Floor(line(OPENS), nell)),
            custody =
                Sitting.Custody(
                    nell,
                    morning,
                    nextMorning,
                ),
            voices = mapOf("P01" to "kit"),
        )

    private fun line(pc: Int) = StoryLine(SeasonId("s1"), EPISODE, pc)

    private fun encoded(value: Sitting) = Json.encodeToJsonElement(Sitting.serializer(), value)

    @Test
    fun aSittingComesBackFromItsTableUnchanged() {
        val table = mapOf("first" to sitting)
        assertEquals(table, Sittings.TABLE.decode(Sittings.TABLE.encode(table)))
    }

    @Test
    fun aPlainSittingWritesOnlyWhatItHas() {
        val plain = sitting.copy(floors = emptyList(), custody = null, voices = emptyMap())
        val expected = setOf("name", "kind", "from", "until", "seats", "moves", "degrees")
        assertEquals(expected, encoded(plain).jsonObject.keys)
    }

    /** After a chat the script goes on in a scene, and no line says that he puts the phone away. */
    @Test
    fun aSceneLeadsBackIntoTheRoom() {
        val chat = OpContext.InThread(ThreadId("nell"))
        val hall = Op.Scene(PlaceId("hall"), emptyList())
        val ops =
            listOf(
                Op.Narrate(listOf("Rain.")),
                Op.Enter(chat),
                Op.Narrate(listOf("She writes.")),
                hall,
                Op.Lock("End", true),
            )
        val header = PackHeader(TitleId("small"), SeasonId("s1"), EPISODE, "One", morning.date, "")
        val pack = EpisodePack(header, ops)
        assertEquals(
            listOf(OpContext.InScene, chat, chat, OpContext.InScene, OpContext.InScene),
            ops.indices.map(pack::place),
        )
        val here = sitting.copy(from = line(ops.lastIndex), floors = emptyList(), moves = emptyList())
        assertEquals(setOf<OpContext>(OpContext.InScene), pack.places(here))
        assertEquals(
            setOf(OpContext.InScene, chat),
            pack.places(here.copy(floors = listOf(Sitting.Floor(line(OPENS), nell)))),
        )
    }

    private companion object {
        const val EPISODE = 1
        const val OPENS = 2
        const val ENDS = 20
        const val FIRST = 3
        const val SECOND = 5
        const val PAIR = 2
    }
}
