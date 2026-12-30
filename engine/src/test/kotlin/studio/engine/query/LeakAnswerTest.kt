package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.laidOut
import studio.engine.perform
import studio.engine.sample
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.vm.ToolKinds
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.LeakRow
import studio.script.model.story.LedgerTable
import studio.script.model.story.Told
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Two people got two wordings, and a third one says one of them. The numbers are the ops of [evening]. */
@Suppress("MagicNumber")
internal class LeakAnswerTest {
    private val fixture = sample()
    private val hour = FactId("hour")
    private val nine = "Nine sharp, under the lamp"
    private val ten = "Ten past nine, behind the shed"
    private val evening =
        listOf(
            inThread(ONA_CHAT),
            say(PLAYER, nine),
            inThread(TOVE_CHAT),
            say(PLAYER, ten),
            inThread(CLUB),
            say(TOVE, "Under the lamp, then."),
        )
    private val faces = listOf(ContactTarget(ONA), ContactTarget(TOVE))
    private val messages = listOf(Target.Message(ONA_CHAT, nine), Target.Message(TOVE_CHAT, ten))

    @Test
    fun theSentenceLiesBesideHisOwnAndNothingSaysWhichOneFits() =
        play(ask(faces)) { frame ->
            val leak = assertNotNull(Ledgers.leak(frame))
            assertEquals(listOf(TOVE, CLUB, "Under the lamp, then."), leak.came.run { listOf(from, on, words) })
            assertEquals(listOf(nine to ONA_CHAT, ten to TOVE_CHAT), leak.mine.map { it.words to it.on })
            assertEquals(persistentListOf(ONA, TOVE), leak.faces, "Rask has not been met, and a number is no face")
            for (secret in listOf("hour", "WAY", "RIGHT", "Label")) assertFalse(secret in "$leak", secret)
        }

    @Test
    fun aFaceOrAMessageIsTheAnswer() {
        for ((option, face) in listOf(ONA, TOVE).withIndex()) {
            answers(faces, option) { frame, miss -> Ledgers.name(director, frame, face, miss) }
        }
        for (option in messages.indices) {
            answers(messages, option) { frame, miss ->
                val leak = assertNotNull(Ledgers.leak(frame))
                assertEquals(persistentListOf<ContactId>(), leak.faces, "it asks for a message")
                Ledgers.name(director, frame, leak.mine[option], miss)
            }
        }
    }

    @Test
    fun whomHeDoesNotKnowAndWhatHeHasNotSentIsNoAnswer() =
        play(ask(faces)) { frame ->
            val none = { _: SessionState -> error("It is not counted either") }
            val mine = assertNotNull(Ledgers.leak(frame)).mine.first()
            assertFalse(Ledgers.name(director, frame, RASK, none))
            assertFalse(Ledgers.name(director, frame, PLAYER, none))
            assertFalse(Ledgers.name(director, frame, mine, none), "it asks for a face")
            val early = frame.copy(view = RevealedWorld(frame.view.raw, frame.view.revealed.dec(), frame.view.pack))
            assertNull(Ledgers.leak(early), "the sentence has not come yet")
        }

    @Test
    fun onlyHisOwnWordsCanBeNamed() =
        play(ask(messages)) { frame ->
            val none = { _: SessionState -> error("It is not counted either") }
            val leak = assertNotNull(Ledgers.leak(frame))
            val hers = leak.came.run { Ledgers.Version(checkNotNull(on), seq, words) }
            assertFalse(Ledgers.name(director, frame, hers, none))
            assertFalse(Ledgers.name(director, frame, leak.mine.first().copy(words = "Half ten"), none))
            assertFalse(Ledgers.name(director, frame, TOVE, none), "it asks for a message")
        }

    /** An empty conversation stands in the cast long before the story comes to it. */
    @Test
    fun aConversationThatHasNotBegunGivesNobodyAway() {
        val (chat, host) = watchCast.threads.first().run { kind to host }
        for ((old, known) in listOf(false to listOf(ONA, TOVE), true to listOf(ONA, TOVE, RASK))) {
            val rask = ThreadDef(ThreadId("rask"), "Rask", chat, "Rask", host, listOf(PLAYER, RASK), old)
            play(ask(faces), Cast(watchCast.contacts, watchCast.threads + rask)) { frame ->
                assertEquals(known, assertNotNull(Ledgers.leak(frame)).faces)
            }
        }
    }

    /** Rask is in the list of a phone that he does not have in his hand. */
    @Test
    fun aFaceOnAnotherPhoneIsNotNamed() {
        val (chat, host) = watchCast.threads.first().run { kind to host }
        val rask = ThreadDef(ThreadId("rask"), "Rask", chat, "Rask", host, listOf(PLAYER, RASK), true)
        play(ask(faces), Cast(watchCast.contacts, watchCast.threads + rask), listOf(rask.id)) { frame ->
            assertEquals(listOf(ONA, TOVE), assertNotNull(Ledgers.leak(frame)).faces)
            val met = persistentSetOf(RASK)
            assertEquals(listOf(ONA, TOVE), assertNotNull(Ledgers.leak(frame, met)).faces, "last evening, elsewhere")
        }
    }

    @Test
    fun aSentenceAtTheDoorHasNoConversation() {
        val door = listOf(Op.Enter(OpContext.InScene), Op.Narrate(listOf("A voice:", "under the lamp.")))
        play(ask(faces, spoken = door)) { frame ->
            val came = assertNotNull(Ledgers.leak(frame)).came
            assertEquals(listOf(null, null, "A voice: under the lamp."), came.run { listOf(from, on, words) })
        }
    }

    @Test
    fun aFaceThatIsNoAnswerIsAMissAndTheQuestionStands() =
        play(ask(faces.take(1))) { frame ->
            var missed = 0
            Ledgers.name(director, frame, TOVE) { missed++ }
            advanceUntilIdle()
            assertEquals(1, missed)
            assertNotNull(Ledgers.leak(director.state.value))
        }

    /** Rask comes into the group only after the question, and Ona has left it before. */
    @Test
    fun aFaceIsKnownFromTheFirstMeetingOn() {
        val come = pill("group.added", "who" to "Tove", "target" to "Rask")
        play(ask(faces, before = listOf(inThread(CLUB), come))) { frame ->
            assertEquals(persistentListOf(ONA, TOVE, RASK), Ledgers.leak(frame)?.faces)
            val early = Watching(frame.copy(view = RevealedWorld(frame.view.raw, 0, frame.view.pack)), emptyList())
            assertFalse(early.met(RASK, CLUB))
        }
        val left = pill("group.left", "who" to "Rask")
        play(ask(faces, before = listOf(inThread(CLUB), come, left))) { frame ->
            assertEquals(persistentListOf(ONA, TOVE, RASK), Ledgers.leak(frame)?.faces, "gone, not forgotten")
        }
    }

    /** Rask stood at his door last night and has not written since. */
    @Test
    fun whomHeMetLastEveningCanBeNamed() {
        val door = listOf(Op.Enter(OpContext.InScene), say(RASK, "Come in."))
        val last = EpisodePack(fixture.second.header, door + Op.Lock("End", true))
        twoEvenings(last, ask(faces + ContactTarget(RASK))) { session ->
            val frame = session.state.value
            assertEquals(persistentListOf(ONA, TOVE), Ledgers.leak(frame)?.faces, "this evening alone")
            val met = wait { Ledgers.met(session, frame) }
            assertEquals(setOf(RASK), met)
            assertEquals(persistentListOf(ONA, TOVE, RASK), Ledgers.leak(frame, met)?.faces)
            val over = frame.copy(playback = frame.playback.dec())
            assertEquals(emptySet(), wait { Ledgers.met(session, over) })
            assertEquals(emptySet(), session.known(over), "an evening that is over knows nobody")
            // Nobody asks again: what the page has waited for still counts.
            assertEquals(
                listOf(0, 1, 2),
                session.localToolOptions(frame, 9, 0).map { it.index },
                "the list names him too",
            )
            assertTrue(Ledgers.name(session, frame, RASK) { error("He is an answer") })
            time.advanceUntilIdle()
            assertTrue(FlagId("WAY2") in session.state.value.view.raw.flags)
        }
    }

    @Test
    fun heMayWalkAwayAndLookAndComeBack() =
        play(ask(faces)) { frame ->
            val asked = assertNotNull(Ledgers.leak(frame))
            for (thread in listOf(ONA_CHAT, TOVE_CHAT, CLUB)) {
                perform(Intent.Route(thread.value, thread, director.state.value.playback))
                assertEquals(asked, Ledgers.leak(director.state.value))
            }
            assertTrue(Ledgers.name(director, director.state.value, ONA) {})
        }

    /** The places of a new kind of tool. The robot is the fourth, in LeakMovesTest; the coach lives with the sheet. */
    @Test
    fun theKindIsKnownInEveryPlace() {
        assertTrue("leak" in ToolKinds.counted && "leak" in ToolKinds.roaming)
        assertFalse("leak" in ToolKinds.argued)
        play(ask(messages)) { frame ->
            assertTrue(assertNotNull(frame.interaction).roams)
            val listed = director.localToolOptions(frame, 9, 0).map { it.index }
            assertEquals(messages.indices.toList(), listed, "without the sheet the list can still be answered")
        }
        play(ask(faces + ContactTarget(RASK))) { frame ->
            val named = director.localToolOptions(frame, 9, 0).map { it.index }
            assertEquals(faces.indices.toList(), named, "nor does the list name a stranger")
        }
        play(ask(faces, came = 99)) { assertNull(Ledgers.leak(it), "nothing came back in this world") }
        play(ask(faces, tool = "search")) { assertNull(Ledgers.leak(it)) }
    }

    private fun answers(
        options: List<Target>,
        option: Int,
        name: SessionClock.(SessionState, (SessionState) -> Unit) -> Boolean,
    ) = play(ask(options)) { frame ->
        assertTrue(name(frame) { error("$option is an answer") })
        advanceUntilIdle()
        val now = director.state.value
        assertEquals(
            setOf(FlagId("WAY$option")),
            now.view.raw.flags
                .filter { it.value.startsWith("WAY") }
                .toSet(),
        )
        assertNull(Ledgers.leak(now), "it is answered")
    }

    private fun ask(
        targets: List<Target>,
        before: List<Op> = emptyList(),
        tool: String = "leak",
        came: Int? = null,
        spoken: List<Op> = emptyList(),
    ): EpisodePack {
        val options =
            targets.mapIndexed { index, target ->
                val flag = listOf(FlagId("WAY$index"))
                OptionDef("Label $index", result = ChoiceResult.RIGHT, targets = listOf(target), flags = flag)
            }
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Whose copy?", null, options)
        val ops = before + evening + spoken + Op.Ask(0) + inThread(ONA_CHAT) + say(ONA, "Well?") + Op.Lock("End", true)
        val shift = before.size
        val ask = ops.indexOf(Op.Ask(0))
        val other = LeakRow(shift, FactId("door"), listOf(1 + shift))
        val told =
            listOf(
                Told(hour, ONA, "a", 1 + shift, by = PLAYER, on = ONA_CHAT),
                Told(hour, TOVE, "b", 3 + shift, by = PLAYER, on = TOVE_CHAT),
            )
        val table =
            LedgerTable(told, leaks = listOf(other, LeakRow(ask, hour, listOf(came ?: (ask - 1)))))
        return EpisodePack(
            fixture.second.header,
            ops,
            listOf(question),
            direction = mapOf(LedgerTable.TABLE.name to LedgerTable.TABLE.encode(table)),
        )
    }

    private fun play(
        episode: EpisodePack,
        cast: Cast = watchCast,
        elsewhere: List<ThreadId> = emptyList(),
        look: SessionClock.(SessionState) -> Unit,
    ): Unit =
        (fixture.first.copy(cast = cast) to episode).laidOut(elsewhere).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            while (time.director.state.value.interaction == null) {
                val waiting = time.director.state.value.director
                val next = waiting.notices.lastOrNull()?.context as? OpContext.InThread
                time.perform(next?.let(Intent::Focus) ?: Intent.Play(Input.Send))
            }
            time.look(time.director.state.value)
        }
}
