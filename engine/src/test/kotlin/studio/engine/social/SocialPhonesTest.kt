package studio.engine.social

import kotlinx.collections.immutable.persistentSetOf
import studio.engine.CheckedVm
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.StreamState
import studio.engine.vm.StoryRows
import studio.engine.world.Inventory
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.StreamCount
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.model.story.Account
import studio.script.model.story.Device
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * One night on two phones that both have the app. The first one is read until 22:05, the second from 21:30 on,
 * and then it is 21:40 again on the first.
 */
@Suppress("MagicNumber")
internal class SocialPhonesTest {
    private val hers = ThreadId("ash-wall")
    private val his = ThreadId("kit-wall")
    private val title =
        villageTitle.copy(
            cast =
                Cast(
                    villageTitle.cast.contacts,
                    listOf(hers, his).map {
                        ThreadDef(it, "Ann", ThreadKind.APP, "$it", square, listOf(me.id, ann, bo), preexisting = true)
                    },
                ),
            tables =
                mapOf(
                    PhonesTable.TABLE.name to
                        PhonesTable.TABLE.encode(
                            PhonesTable(
                                listOf(hers to "ash", his to "kit").map { (page, who) ->
                                    Device(PhoneId(who), ContactId(who), listOf(page))
                                },
                            ),
                        ),
                ),
            seeds =
                SeedHistory(
                    listOf(
                        SeedEntry(-2, hers, day(1, 9), ann, "Old, on hers"),
                        SeedEntry(-1, his, day(1, 9), ann, "Old, on his"),
                    ),
                ),
        )

    private fun handOver(
        to: String,
        at: StoryInstant,
    ) = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to to, "holder" to to)), at)

    private fun notice(at: StoryInstant) = Op.Sys(SysEvent("app.notice"), at)

    /** The number of each line is its row. */
    private val night =
        listOf(
            Op.Enter(OpContext.InThread(hers)),
            say("Light in the tower", day(1, 21)),
            say("The lamp is out", day(1, 22)),
            Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to "Light on the bridge")), day(1, 22, 5)),
            handOver("kit", day(1, 21, 30)),
            Op.Enter(OpContext.InThread(his)),
            say("Who took the boat?", day(1, 21, 35), bo),
            handOver("ash", day(1, 21, 40)),
            Op.Enter(OpContext.InThread(hers)),
            say("Nobody answers", day(1, 21, 45)),
            say("Midnight soon", day(1, 22, 5)),
            Op.Lock("Night", true),
        )
    private val social =
        SocialTable(
            story = listOf(Story("lamp", pc(2), minutes = 600)),
            account = listOf(Account(bo, "Boats")),
        )
    private val edits = EditTable(listOf(Edit(pc(3), pc(1))))
    private val turns = PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("ash"), ContactId("ash")))
    private val twoPhones = pack(1, night, social, edits).withTables(mapOf(turns))

    private fun frame(
        revealed: Int,
        pack: EpisodePack = twoPhones,
        vararg kept: PlayerPin,
    ): SessionState {
        val step = CheckedVm.run(pack, World.start(title, pack))
        val world = step.world.copy(inventory = Inventory(playerPins = persistentSetOf(*kept)))
        val view = RevealedWorld(world, revealed, pack, StoryRows.Builder().record(step).build())
        val screen = DirectorState(revealed = revealed, locked = false, focus = OpContext.InApp(square))
        return SessionState(view, screen, SessionStatus.PLAYING)
    }

    private fun SessionState.said() =
        Social
            .feed(this, square)
            .entries
            .filterIsInstance<Social.PostView>()
            .map { it.words }

    private fun SessionState.up() = Social.feed(this, square).stories.map { it.words }

    @Test
    fun theSecondPhoneShowsNothingOfTheFirst() {
        val lamp = PlayerPin(hers, 2, 1)
        assertEquals(listOf("Light on the bridge", "Old, on hers"), frame(3).said())
        assertEquals(listOf<String?>("The lamp is out"), frame(3).up())
        val taken = Social.feed(frame(4, twoPhones, lamp), square)
        assertEquals(listOf("Old, on his"), frame(4).said())
        assertEquals(emptyList(), taken.stories + taken.kept)
        val now = frame(5)
        assertEquals(listOf("Who took the boat?", "Old, on his"), now.said())
        for (word in listOf("light", "lamp", "hers")) {
            assertEquals(emptyList(), Social.search(now, Social.feed(now, square)).find(word), word)
        }
        assertEquals("Boats", Social.account(now, square, Social.Past.None, bo)?.about)
        assertNull(Social.account(frame(8), square, Social.Past.None, bo), "he said it on the other phone")
    }

    /** What stood there at 22:00 and 22:05 is not there at 21:40, neither the post nor the new words. */
    @Test
    fun aPhoneThatComesBackEarlierShowsWhatItShowedAtThatMinute() {
        for (revealed in 6..7) {
            assertEquals(emptyList(), frame(revealed).up())
            assertEquals(listOf("Light in the tower", "Old, on hers"), frame(revealed).said().takeLast(2))
        }
        assertEquals(listOf("Nobody answers", "Light in the tower", "Old, on hers"), frame(7).said())
        assertEquals(listOf("Midnight soon", "Nobody answers", "Light on the bridge", "Old, on hers"), frame(8).said())
        assertEquals(listOf<String?>("The lamp is out"), frame(8).up())
    }

    @Test
    fun aPhoneCountsAndReadsOnlyWhatIsThere() {
        assertEquals(listOf(0, 1, 2, 2, 0, 1, 1, 2, 4), (0..8).map { Social.unread(frame(it), square) })
        assertNull(Social.attend(frame(4), square), "what waits on the other phone turns no page here")
        assertEquals(Intent.Focus(OpContext.InThread(his)), Social.attend(frame(5), square))
        val back = frame(6)
        val open = back.copy(director = back.director.copy(focus = OpContext.InThread(hers)))
        assertEquals(1, assertIs<Intent.Read>(Social.attend(open, square)).through)
    }

    @Test
    fun theSearchOfThePhoneFindsNoPageOfAnotherOneAndNothingThatIsStillToCome() {
        fun gone(revealed: Int) =
            frame(revealed)
                .goneLines(Social.Past.None)
                .filter { it.seq > 0 }
                .map { it.thread to it.seq }
                .toSet()
        assertEquals(emptySet(), gone(3))
        assertEquals(setOf(hers to 1, hers to 2), gone(5))
        assertEquals(setOf(his to 5, hers to 2), gone(7))
        assertEquals(setOf(his to 5), gone(8))
    }

    /** Both phones saw a broadcast. The one on his was opened last. */
    @Test
    fun theRoomIsTheOneOfThePhoneInHand() {
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(hers)),
                notice(day(1, 21)),
                say("Whose light is it?", day(1, 21, 10), bo),
                notice(day(1, 21, 20)),
                handOver("kit", day(1, 21, 5)),
                Op.Enter(OpContext.InThread(his)),
                notice(day(1, 21, 6)),
                say("I see you", day(1, 21, 7), bo),
                handOver("ash", day(1, 21, 15)),
                Op.Enter(OpContext.InThread(hers)),
                say("Come down", day(1, 21, 21), bo),
                Op.Lock("Night", true),
            )
        val streams =
            listOf(
                StreamDef(
                    square,
                    pc(1),
                    counts = listOf(StreamCount(pc(1), viewers = 61), StreamCount(pc(3), viewers = 90)),
                ),
                StreamDef(square, pc(6), counts = listOf(StreamCount(pc(6), viewers = 7))),
            )
        val table = StreamTable.TABLE.name to StreamTable.TABLE.encode(StreamTable(streams))
        val pack = pack(1, ops).withTables(mapOf(turns), mapOf(table))

        fun room(revealed: Int) =
            Social.room(frame(revealed, pack), square).let { room ->
                (room.state as? StreamState.Live)?.viewers to room.said.map { it.words() }
            }
        assertEquals(90L to listOf<String?>("Whose light is it?"), room(3))
        assertEquals(Social.RoomView(), Social.room(frame(4, pack), square))
        assertEquals(7L to listOf<String?>("I see you"), room(6))
        assertEquals(61L to listOf<String?>("Whose light is it?"), room(7), "at 21:15 nobody has counted 90 yet")
        assertEquals(90L to listOf<String?>("Whose light is it?", "Come down"), room(8))
    }

    private fun Social.Line.words() = (body as? Body.Text)?.text

    /** The same rows without a word about phones: every page is his, and no row is weighed against the clock. */
    @Test
    fun aTitleThatIsOnePhoneKeepsAllItWasShown() {
        val one = frame(7, pack(1, night, social, edits))
        val all = listOf("Nobody answers", "Who took the boat?", "Light on the bridge", "Old, on his", "Old, on hers")
        assertEquals(all, one.said())
        assertEquals(listOf<String?>("The lamp is out"), one.up())
        assertEquals(4, Social.unread(one, square))
        assertEquals(emptySet(), one.goneLines(Social.Past.None))
        assertNotNull(Social.attend(one, square))
    }
}
