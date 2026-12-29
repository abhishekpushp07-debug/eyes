package studio.engine

import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import studio.engine.director.Pace
import studio.engine.query.CallLog
import studio.engine.query.CallLog.Way
import studio.engine.query.Selectors
import studio.engine.query.callLog
import studio.engine.query.callWords
import studio.engine.query.incomingMessages
import studio.engine.query.permitsAnswer
import studio.engine.save.AtomicStore
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.CallScript
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Two evenings of one phone: three missed, one taken, one turned down, one placed and kept, one that rang for nobody. */
internal class CallLogTest {
    private val fixture: Pair<TitlePack, EpisodePack> = sample()
    private val chat =
        fixture.first.cast.threads
            .first { it.kind == ThreadKind.CHAT }
    private val peer =
        fixture.first.cast.contacts
            .first { it.kind != ContactKind.ME && it.id in chat.members }
    private val line =
        ThreadDef(ThreadId("call-peer"), "CALL · Peer", ThreadKind.CALL, peer.name, chat.host, listOf(peer.id))
    private val oldChat =
        ThreadDef(ThreadId("old-peer"), "ARCHIVE · Peer", ThreadKind.ARCHIVE, peer.name, chat.host, chat.members)
    private val title = fixture.first.let { it.copy(cast = Cast(it.cast.contacts, it.cast.threads + line + oldChat)) }

    private var pace = Pace.INSTANT

    private val monday =
        listOf(
            enter(chat),
            say("Written yesterday"),
            // He reads in an old chat about a call of last year. It is no call of this evening.
            enter(oldChat),
            ring("call.incoming"),
            ended("3 min 20 sec"),
            enter(chat),
            Op.Sys(SysEvent("call.missed", mapOf("n" to "3", "who2" to peer.name)), EVENING),
            ring("call.incoming"),
            enter(line),
            say("Zebra"),
            ended("0 min 52 sec"),
            Op.Lock("Night", true),
        )
    private val tuesday =
        listOf(
            enter(chat),
            say("Written today"),
            ring("call.incoming"),
            Op.Ask(ANSWER),
            ring("call.dialing"),
            enter(line),
            say("Giraffe"),
            enter(chat),
            say("Meanwhile"),
            enter(line),
            say("Okapi"),
            ended("1 min 5 sec"),
            ring("call.dialing"),
            enter(chat),
            say("Nobody there"),
            Op.Ask(LAST),
        )
    private val asked =
        InteractionDef(
            Presentation.DIALOG,
            null,
            Resolution.COMMIT,
            "Take it?",
            null,
            listOf(OptionDef("Yes"), OptionDef("No")),
        )

    @Test
    fun fiveKindsOfCallAreReadInStoryOrderAcrossTwoEveningsAndARestore() {
        val store = AtomicStore(MemoryFileSpace())
        val before =
            rig(store).use { rig ->
                rig.open().also { rig.twoEvenings(it) }.let { rig.log(it).also { _ -> rig.close(it) } }
            }
        assertEquals(
            listOf(Way.Missed, Way.Answered, Way.Declined, Way.Placed, Way.NoAnswer),
            before.calls.map { it.way },
        )
        assertEquals(listOf(FIRST, FIRST, NEXT, NEXT, NEXT), before.calls.map { it.episode })
        assertEquals(listOf(null, TAKEN, null, KEPT, null), before.calls.map { it.seconds })
        assertEquals(listOf(null, null, null, line.id, null), before.calls.map { it.kept })
        assertEquals(setOf(peer.id), before.calls.map { it.contact }.toSet())
        val missed = before.calls.first()
        assertEquals(listOf(GROUP, EVENING), listOf(missed.times, missed.at))
        assertEquals(FIRST, before.unseen)
        val after = evening(store, seen = FIRST) { }
        assertEquals(before.copy(unseen = NONE), after)
    }

    @Test
    fun aSpokenWordIsFoundNowhereAndTheSameWordInAKeptCallOnce() {
        rig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            rig.twoEvenings(session)
            PhoneSearch(session, title).use { index ->
                rig.time.scope.launch { index.prepareHistory() }
                rig.time.advanceUntilIdle()
                assertTrue(index.query("Zebra").isEmpty())
                assertEquals(listOf(line.id), index.query("Giraffe").map { it.thread })
                assertEquals(listOf(line.id), index.query("Okapi").map { it.thread })
                assertEquals(listOf(chat.id), index.query("yesterday").map { it.thread })
            }
            var rows = emptyList<Item>()
            rig.time.scope.launch { rows = session.history(line.id).map { it.item } }
            rig.time.advanceUntilIdle()
            assertEquals(
                listOf("Giraffe", "Okapi"),
                rows.filterIsInstance<Item.Bubble>().map { (it.body as Body.Text).text },
            )
            rig.close(session)
        }
    }

    /** He may read again what was said while the call stands. What came in the chat meanwhile is not part of it. */
    @Test
    fun theWordsOfACallAreThereUntilItGoes() {
        pace = Pace.NORMAL
        rig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            val words = mutableListOf<List<String>>()
            rig.time.observe(session.state) { frame ->
                val now = frame.callWords().map { ((it as Item.Bubble).body as Body.Text).text }
                if (words.lastOrNull() != now) words += now
            }
            rig.twoEvenings(session)
            val placed = listOf(listOf("Giraffe"), listOf("Giraffe", "Okapi"))
            assertEquals(listOf(emptyList(), listOf("Zebra"), emptyList()) + placed + listOf(emptyList()), words)
            rig.close(session)
        }
    }

    @Test
    fun onlyAKeptWordCanBeHeldAgainstSomebody() {
        for (kept in listOf(true, false)) {
            rig(AtomicStore(MemoryFileSpace()), kept).use { rig ->
                val session = rig.open()
                rig.twoEvenings(session)
                val frame = session.state.value
                val word =
                    frame.view
                        .items(OpContext.InThread(line.id))
                        .filterIsInstance<Item.Bubble>()
                        .single { it.body == Body.Text("Giraffe") }
                val target = Target.Message(line.id, "Giraffe")
                val quote = Input.Submit(LAST, target, seq = word.seq)
                assertEquals(kept, session.permitsAnswer(frame, quote, listOf(target)))
                rig.close(session)
            }
        }
    }

    @Test
    fun aCallIsNoConversationAndNothingInItIsUnread() {
        rig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            rig.play(session)
            val state = session.state.value
            var listed = emptyList<ThreadId>()
            rig.time.observe(Selectors(session.state).threadRows) { rows -> listed = rows.map { it.id } }
            assertTrue(chat.id in listed && line.id !in listed)
            assertEquals(
                emptyList(),
                state.view
                    .incomingMessages()
                    .getValue(line.id)
                    .toList(),
            )
            rig.close(session)
        }
    }

    private fun evening(
        store: AtomicStore,
        seen: Int? = null,
        play: SaveRig.(TitleSession) -> Unit,
    ): CallLog =
        rig(store).use { rig ->
            val session = rig.open()
            rig.play(session)
            rig.log(session, seen).also { rig.close(session) }
        }

    private fun rig(
        store: AtomicStore,
        kept: Boolean = true,
    ): SaveRig {
        val fields = JsonObject(mapOf("kept" to JsonPrimitive(kept)))
        val roles =
            buildJsonArray {
                add(JsonPrimitive("answer"))
                add(JsonPrimitive("decline"))
            }
        val direction =
            mapOf(
                "choice.${tuesday.indexOf(Op.Ask(ANSWER))}" to JsonObject(mapOf("call" to roles)),
                "call.${tuesday.indexOf(enter(line))}" to fields,
            )
        val packs =
            listOf(
                EpisodePack(fixture.second.header, monday),
                EpisodePack(sample(episode = NEXT).second.header, tuesday, listOf(asked, asked), direction = direction),
            ).map { it.withHashes() }
        return SaveRig(store, source = SamplePacks { _, episode -> title to packs[episode.dec()] })
    }

    private fun SaveRig.twoEvenings(session: TitleSession) {
        play(session)
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        session.intent(Intent.StartEpisode(NEXT))
        play(session)
        session.intent(Intent.Play(Input.Choose(ANSWER, DECLINE)))
        play(session)
    }

    /** A thumb that opens whatever the story waits for. */
    private fun SaveRig.play(session: TitleSession) {
        session.intent(Intent.Unlock())
        session.intent(Intent.SetPace(pace))
        repeat(TURNS) {
            for (thread in listOf(chat, oldChat, line)) {
                session.intent(Intent.Focus(OpContext.InThread(thread.id)))
                time.advanceUntilIdle()
            }
        }
    }

    private fun SaveRig.log(
        session: TitleSession,
        seen: Int? = null,
    ): CallLog {
        var earlier = emptyList<CallLog.Entry>()
        val frame = session.state.value
        time.scope.launch { earlier = session.pastCalls(frame) }
        time.advanceUntilIdle()
        return frame.callLog(earlier, seen)
    }

    private fun enter(thread: ThreadDef): Op = Op.Enter(OpContext.InThread(thread.id))

    private fun say(text: String): Op = Op.Say(peer.id, Body.Text(text))

    private fun ring(kind: String): Op = Op.Sys(SysEvent(kind, mapOf("who" to peer.name)))

    private fun ended(length: String): Op =
        Op.Sys(SysEvent(CallScript.ENDED, mapOf("who" to peer.name, "dur" to length)))

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val NEXT = 2
        const val ANSWER = 0
        const val DECLINE = 1
        const val LAST = 1
        const val GROUP = 3
        const val TAKEN = 52
        const val KEPT = 65
        const val TURNS = 5
        const val MINUTE = 30_000_000L
        val EVENING = StoryInstant(MINUTE)
    }
}
