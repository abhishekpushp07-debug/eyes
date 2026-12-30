package studio.engine.social

import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import studio.engine.CheckedVm
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.edit.strayEdits
import studio.engine.edit.worded
import studio.engine.edit.words
import studio.engine.perform
import studio.engine.query.Selectors
import studio.engine.search.PhoneSearch
import studio.engine.session.History
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.StreamState
import studio.engine.sessionClock
import studio.engine.vm.StoryRows
import studio.engine.vm.evidenceId
import studio.engine.world.Inventory
import studio.engine.world.PlayerPin
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.StreamCount
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.Device
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The page of the pond lies on one phone and that of the lake on another. The first phone is left late in the evening and
 * comes back at an earlier minute. The minute alone says what stands there: nothing on it knows what came after.
 */
@Suppress("MagicNumber")
internal class SocialWayBackTest {
    private val turns = PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("pond"), ann))
    private val village =
        villageTitle.copy(
            tables =
                mapOf(
                    PhonesTable.TABLE.name to
                        PhonesTable.TABLE.encode(
                            PhonesTable(
                                listOf("pond" to listOf(pond, talk), "lake" to listOf(lake)).map { (phone, chats) ->
                                    Device(PhoneId(phone), ann, chats)
                                },
                            ),
                        ),
                ),
        )
    private val here = OpContext.InThread(pond)
    private val there = OpContext.InThread(lake)

    private fun handOver(
        to: ThreadId,
        at: StoryInstant,
    ) = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to to.value, "holder" to "ann")), at)

    private val end = Op.Lock("Night", true)

    private fun notice(at: StoryInstant) = Op.Sys(SysEvent("app.notice"), at)

    private fun changed(
        words: String,
        at: StoryInstant,
    ) = Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to words)), at)

    private fun EpisodePack.at(
        revealed: Int,
        season: SeasonState = SeasonState(),
        vararg kept: PlayerPin,
    ): SessionState {
        val step = CheckedVm.run(this, World.start(village, this, season.carryFor(header.episode)))
        val world = step.world.copy(inventory = Inventory(playerPins = persistentSetOf(*kept)))
        val view = RevealedWorld(world, revealed, this, StoryRows.Builder().record(step).build())
        val screen = DirectorState(revealed = revealed, locked = false, focus = OpContext.InApp(square))
        return SessionState(view, screen, SessionStatus.PLAYING)
    }

    /** Until 22:05 the post says "tower" and the other one is still up. The number of each line is its row. */
    private val evening =
        listOf(
            Op.Enter(here),
            say("Light in the tower", day(1, 21)),
            say("The door was open", day(1, 21, 5)),
            changed("Light on the bridge", day(1, 22, 5)),
            Op.Sys(SysEvent(Edit.DELETED), day(1, 22, 5)),
            handOver(lake, day(1, 21, 30)),
            Op.Enter(there),
            say("Who took the boat?", day(1, 21, 35), bo),
            handOver(pond, day(1, 21, 40)),
            Op.Enter(here),
            say("Nobody answers", day(1, 21, 45)),
            say("Midnight soon", day(1, 22, 5)),
        )
    private val edits = EditTable(listOf(Edit(pc(3), pc(1)), Edit(pc(4), pc(2))))

    /** The first [lines] of the evening. What the search of the phone then finds for each word, and what the page says. */
    private fun searched(
        lines: Int,
        vararg typed: String,
    ): Pair<List<List<Int>>, List<String>> {
        val asked = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "?", null, listOf(OptionDef("Yes")))
        val pack =
            EpisodePack(pack(1, evening).header, evening.take(lines) + Op.Ask(0) + end, listOf(asked))
                .withTables(mapOf(turns), mapOf(EditTable.TABLE.name to EditTable.TABLE.encode(edits)))
        return (village to pack).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            for (page in listOf(here, there, here)) {
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(page))
            }
            val frame = time.director.state.value
            assertEquals(evening.take(lines).count { it !is Op.Enter }, frame.view.revealed)
            val found =
                PhoneSearch(time.director, village).use { phone ->
                    typed.map { word -> phone.query(word).map { it.seq } }
                }
            found to frame.view.worded(here).words()
        }
    }

    @Test
    fun theSearchOfThePhoneKnowsNoWordsThatStandThereOnlyLater() {
        val typed = arrayOf("tower", "bridge", "door", "boat", "soon")
        val (then, before) = searched(11, *typed)
        assertEquals(listOf(listOf(1), emptyList(), listOf(2), emptyList(), emptyList()), then)
        assertEquals(listOf("Last winter", "Light in the tower", "The door was open", "Nobody answers"), before)
        val (now, after) = searched(12, *typed)
        assertEquals(listOf("Last winter", "Light on the bridge", "-", "Nobody answers", "Midnight soon"), after)
        assertEquals(listOf(emptyList(), listOf(1), emptyList(), emptyList(), listOf(9)), now)
    }

    /** The minute takes nothing out of his hands: the new words that he kept at 22:05 stay his, and lead to their post. */
    @Test
    fun whatHeKeptLaterIsHisAlsoAtTheEarlierMinute() {
        val pack = pack(1, evening + end, edits = edits).withTables(mapOf(turns))
        val pin = PlayerPin(pond, 3, 1)
        val selectors = Selectors(MutableStateFlow(pack.at(8, kept = arrayOf(pin))))
        assertEquals(listOf("Light on the bridge"), listOfNotNull(selectors.kept(pin)).words())
        assertEquals(1, selectors.pinOrigin(pin.evidenceId)?.seq)
    }

    /** A chat is no feed: it shows all that it ever got, whatever the clock of its phone says now. */
    @Test
    fun aChatKeepsItsLastWords() {
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(talk)),
                say("Come at ten", day(1, 21), bo),
                changed("Come at nine", day(1, 22, 5)),
                handOver(lake, day(1, 21, 30)),
                handOver(pond, day(1, 21, 40)),
                end,
            )
        val pack = pack(1, ops, edits = EditTable(listOf(Edit(pc(2), pc(1))))).withTables(mapOf(turns))
        assertEquals(
            listOf("Come at nine"),
            pack
                .at(4)
                .view
                .worded(OpContext.InThread(talk))
                .words(),
        )
    }

    /** The post is of the evening before. What changed it today is not there yet either. */
    @Test
    fun aPostOfLastNightHasItsOldWordsUntilItsMinuteComesAgain() =
        runTest {
            val first = pack(1, listOf(Op.Enter(here), say("The boat is mine", day(1, 20)), end))
            val lines =
                listOf(
                    Op.Enter(here),
                    changed("The boat is gone", day(2, 22, 5)),
                    handOver(lake, day(2, 21, 30)),
                    handOver(pond, day(2, 21, 40)),
                    say("Nobody answers", day(2, 21, 45)),
                    say("Midnight soon", day(2, 22, 5)),
                    end,
                )
            val today = EditTable(listOf(Edit(pc(1, 2), pc(1, 1))))
            val second = pack(2, lines, edits = today).withTables(mapOf(turns))
            val season = finished(first).season
            val history = History(village) { if (it.episode == 1) first else second }
            val rows = listOf(1, 3, 4, 5).map { second.at(it, season).view }
            val said = rows.map { history.thread(pond, season, it).map(HistoryItem::item).words() }
            val boat = listOf("gone", "mine", "mine", "gone").map { "The boat is $it" }
            assertEquals(boat, said.map { words -> words.first { "boat" in it } })
            // The search reads the earlier evenings again when this number changes.
            assertEquals(listOf(1, 0, 0, 1), rows.map { it.strayEdits })
        }

    /** The broadcast ended at 21:20 and was forgotten by 21:35. At 21:15 it is on again, and it ends once more at its time. */
    @Test
    fun aBroadcastThatHadEndedIsOnAgainAtTheEarlierMinute() {
        val ops =
            listOf(
                Op.Enter(here),
                notice(day(1, 21)),
                say("Whose light is it?", day(1, 21, 10), bo),
                notice(day(1, 21, 20)),
                say("It is dark", day(1, 21, 35), bo),
                handOver(lake, day(1, 21, 5)),
                handOver(pond, day(1, 21, 15)),
                Op.Enter(here),
                say("Come down", day(1, 21, 21), bo),
                say("Good night", day(1, 21, 31), bo),
                end,
            )
        val stream = StreamDef(square, pc(1), end = pc(3), counts = listOf(StreamCount(pc(1), viewers = 61)))
        val table = StreamTable.TABLE.name to StreamTable.TABLE.encode(StreamTable(listOf(stream)))
        val pack = pack(1, ops).withTables(mapOf(turns), mapOf(table))
        val rooms = (2..8).map { Social.room(pack.at(it), square) }
        val live = 61L
        assertEquals(
            listOf(live, "over", "none", "none", live, "over", "none"),
            rooms.map {
                when (val state = it.state) {
                    is StreamState.Live -> state.viewers
                    is StreamState.Ended -> "over"
                    StreamState.None -> "none"
                }
            },
        )
        assertEquals(listOf<String?>("Whose light is it?"), rooms[4].said.map { (it.body as? Body.Text)?.text })
    }
}
