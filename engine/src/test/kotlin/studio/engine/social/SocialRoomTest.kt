package studio.engine.social

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.CheckedVm
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.director.SceneStarts
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.StreamState
import studio.engine.vm.Input
import studio.engine.vm.StoryRows
import studio.engine.world.Inventory
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.StreamCount
import studio.script.model.StreamCue
import studio.script.model.StreamDef
import studio.script.model.StreamEffect
import studio.script.model.StreamTable
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The live room through its public door: who writes, until when, and never a word before its time. */
@Suppress("MagicNumber")
internal class SocialRoomTest {
    private val beats = listOf("Ann holds up a key", "It is wet")
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(pond)),
            say("Before", day(1, 21)),
            Op.Sys(SysEvent("app.notice", mapOf("app" to "Square", "text" to "Ann is live · 61 watching")), day(1, 22)),
            say("Whose is it?", day(1, 22, 1), bo),
            Op.Narrate(beats, day(1, 22, 2)),
            say("Mine", day(1, 22, 3), me.id),
            Op.Sys(SysEvent("app.notice", mapOf("app" to "Square", "text" to "It has ended")), day(1, 22, 9)),
            say("After", day(1, 22, 11)),
            say("Much later", day(1, 22, 40)),
            Op.Lock("Night", true),
        )
    private val stream =
        StreamDef(
            square,
            pc(2),
            captions = listOf(pc(4)),
            effects = listOf(StreamCue(pc(4), StreamEffect.LightsDown)),
            end = pc(6),
            counts = listOf(StreamCount(pc(2), viewers = 61), StreamCount(pc(4), viewers = 90)),
            clip = AssetId("window"),
        )
    private val pack =
        pack(1, ops).let {
            it.withTables(
                it.tables,
                mapOf(StreamTable.TABLE.name to StreamTable.TABLE.encode(StreamTable(listOf(stream)))),
            )
        }
    private val opening = CheckedVm.run(pack, World.start(villageTitle, pack))

    /** The third line is the player's own and waits for him. */
    private val step = assertNotNull(CheckedVm.apply(pack, opening.world, Input.Send).getOrNull())
    private val rows =
        StoryRows
            .Builder()
            .record(opening)
            .record(step)
            .build()

    private fun room(
        revealed: Int,
        vararg beat: String,
        kept: PlayerPin? = null,
    ): Social.RoomView {
        val scene = SceneStarts(PlaceId("yard"), partialBeats = persistentListOf(*beat)).takeIf { beat.isNotEmpty() }
        val bag = Inventory(playerPins = persistentSetOf<PlayerPin>().addingAll(listOfNotNull(kept)))
        val view = RevealedWorld(step.world.copy(inventory = bag), revealed, pack, rows)
        return Social.room(
            SessionState(view, DirectorState(revealed = revealed, scene = scene), SessionStatus.PLAYING),
            square,
        )
    }

    private fun Social.RoomView.words() = said.map { (it.body as Body.Text).text }

    @Test
    fun theRoomHoldsWhatIsWrittenBetweenItsFirstAndItsLastLine() {
        assertEquals(Social.RoomView(), room(1), "nobody is told before it begins")
        assertEquals(StreamState.Live(pc(2), square, 61, persistentListOf(), null, null), room(2).state)
        assertEquals("", room(2).name)
        val told = room(5)
        assertEquals(listOf("Whose is it?", "Mine"), told.words())
        assertEquals(listOf(bo, me.id), told.said.map { it.from })
        assertEquals("Ann", told.name)
        assertEquals(beats, assertIs<StreamState.Live>(told.state).caption.toList())
        assertNull(told.endedAt)
    }

    @Test
    fun whatHeKeepsInTheRoomIsMarkedThere() {
        val (whose, mine) = room(5).said
        assertEquals(listOf(true, false), room(5, kept = whose.keep).said.map { it.kept })
        assertEquals(listOf(false, true), room(6, kept = mine.keep).said.map { it.kept }, "also when it is over")
    }

    @Test
    fun itsPictureIsThereFromTheFirstLineToTheLast() =
        assertEquals(
            listOf(null, AssetId("window"), AssetId("window"), null, null),
            listOf(1, 2, 5, 6, 8).map { room(it).clip },
        )

    @Test
    fun theEndIsToldWithItsMinuteAndThenTheRoomIsEmpty() {
        for (revealed in 6..7) {
            assertEquals(StreamState.Ended(pc(2)), room(revealed).state)
            assertEquals(day(1, 22, 9), room(revealed).endedAt)
            assertEquals(
                listOf("Whose is it?", "Mine"),
                room(revealed).words(),
                "what comes after the end is no part of it",
            )
        }
        assertEquals(Social.RoomView(), room(8))
    }

    @Test
    fun aLineThatIsOnItsWayShowsItsBeatsAndNoOtherLineIsLookedUp() {
        fun live(room: Social.RoomView) = assertIs<StreamState.Live>(room.state)

        fun caption(room: Social.RoomView) = live(room).caption.toList()
        assertEquals(beats.take(1), caption(room(3, beats[0])))
        assertEquals(emptyList(), caption(room(2, "Whose is it?")), "the next line is no caption")
        val half = live(room(3, "Ann hält einen Schlüssel hoch"))
        val said = "whose line it is does not depend on its words"
        assertEquals(listOf("Ann hält einen Schlüssel hoch") to 90L, half.caption.toList() to half.viewers, said)
        assertEquals(beats, caption(room(4, "Something else")))
        assertNull(live(room(3, beats[0])).effect, "the lamp goes out with the whole line")
        assertEquals(StreamEffect.LightsDown, live(room(4)).effect)
    }

    @Test
    fun anotherAppAndATitleWithoutABroadcastHaveNone() {
        val view = RevealedWorld(step.world, 5, pack, rows)
        val frame = SessionState(view, DirectorState(revealed = 5), SessionStatus.PLAYING)
        assertEquals(Social.RoomView(), Social.room(frame, chat))
        val plain = RevealedWorld(step.world, 5, pack(1, ops), rows)
        assertEquals(
            Social.RoomView(),
            Social.room(SessionState(plain, DirectorState(revealed = 5), SessionStatus.PLAYING), square),
        )
    }

    /** Somebody takes back what he wrote while everybody is watching. The room keeps the place and not the words. */
    @Test
    fun whatIsTakenDownWhileItRunsStandsThereWithoutItsWords() {
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                Op.Sys(SysEvent("app.notice", mapOf("text" to "Ann is live")), day(1, 22)),
                say("I know that key", day(1, 22, 1), bo),
                Op.Sys(SysEvent(Edit.DELETED), day(1, 22, 2)),
                Op.Lock("Night", true),
            )
        val room = opened(ops, EditTable(listOf(Edit(pc(3), pc(2)))))
        assertEquals(listOf<Body?>(Body.Text("I know that key")), room(2).said.map { it.body })
        assertEquals(listOf<Body?>(null), room(3).said.map { it.body })
    }

    /** The head of the room names the page on which somebody wrote last. */
    @Test
    fun theRoomIsNamedAfterThePageThatWroteLast() {
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                Op.Sys(SysEvent("app.notice", mapOf("text" to "Ann is live")), day(1, 22)),
                say("On her page", day(1, 22, 1)),
                Op.Enter(OpContext.InThread(lake)),
                say("On his page", day(1, 22, 2), bo),
                Op.Lock("Night", true),
            )
        val room = opened(ops)
        assertEquals(listOf("", "Ann", "Bo"), (1..3).map { room(it).name })
        assertEquals(listOf("On her page", "On his page"), room(3).words())
    }

    /** A broadcast that opens with the second line of these [ops], after so many lines were told. */
    private fun opened(
        ops: List<Op>,
        edits: EditTable = EditTable(),
    ): (Int) -> Social.RoomView {
        val table = StreamTable(listOf(StreamDef(square, pc(1))))
        val told = pack(1, ops, edits = edits)
        val live = told.withTables(told.tables, mapOf(StreamTable.TABLE.name to StreamTable.TABLE.encode(table)))
        val step = CheckedVm.run(live, World.start(villageTitle, live))
        val lines = StoryRows.Builder().record(step).build()
        return { revealed ->
            val view = RevealedWorld(step.world, revealed, live, lines)
            Social.room(SessionState(view, DirectorState(revealed = revealed), SessionStatus.PLAYING), square)
        }
    }

    /** People go on writing on the page of somebody else while it runs. The name over the room is that of now. */
    @Test
    fun theRoomIsCalledAsThePageThatWasWrittenOnLast() {
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                Op.Sys(SysEvent("app.notice", mapOf("text" to "Ann is live")), day(1, 22)),
                say("Whose is it?", day(1, 22, 1), bo),
                Op.Enter(OpContext.InThread(lake)),
                say("Come over here", day(1, 22, 2), bo),
                Op.Lock("Night", true),
            )
        val told = pack(1, ops)
        val table = StreamTable(listOf(StreamDef(square, pc(1))))
        val live = told.withTables(told.tables, mapOf(StreamTable.TABLE.name to StreamTable.TABLE.encode(table)))
        val step = CheckedVm.run(live, World.start(villageTitle, live))
        val lines = StoryRows.Builder().record(step).build()
        val names =
            (1..3).map { revealed ->
                val view = RevealedWorld(step.world, revealed, live, lines)
                Social.room(SessionState(view, DirectorState(revealed = revealed), SessionStatus.PLAYING), square).name
            }
        assertEquals(listOf("", "Ann", "Bo"), names)
    }
}
