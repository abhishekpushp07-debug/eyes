package studio.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import studio.engine.ClockStory.LATE
import studio.engine.ClockStory.NOW
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.seconds
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What came of the silence is history. An update may change the clock of a question, never an evening that was played. */
internal class TimeoutAfterUpdateTest {
    private val named = pack(seconds(FUSE_S, LATE))
    private val closing = pack(seconds(FUSE_S, null))
    private val changes =
        listOf(
            Change("the clock is gone", named, seconds(null, LATE), OVER),
            Change("the clock and its option are gone", named, seconds(null, null), OVER),
            Change("only the clock is left", named, seconds(FUSE_S, null), OVER),
            Change("another option comes now", named, seconds(FUSE_S, NOW), OVER),
            Change("an option comes where none came", closing, seconds(FUSE_S, LATE), null),
            Change("the clock that closed is gone", closing, seconds(null, null), null),
        )

    @Test
    fun aRunningEveningGoesOnWithWhatTheSilenceBrought() {
        val found =
            changes.associate { change ->
                val after = pack(change.question)
                assertEquals(change.before.header.structureHash, after.header.structureHash)
                change.name to
                    Phone(change.before).use { phone ->
                        phone.silent()
                        phone.update(after)
                        val state = phone.session.state.value
                        Triple(state.status, phone.session.journal.inputs.size, phone.rows())
                    }
            }
        val expected = changes.associate { it.name to Triple(SessionStatus.PLAYING, ONCE, it.told()) }
        assertEquals(expected.lines(), found.lines())
    }

    @Test
    fun aFinishedEveningTellsWhatTheSilenceBrought() {
        val found =
            changes.associate { change ->
                change.name to
                    Phone(change.before).use { phone ->
                        phone.silent()
                        phone.play(Input.Choose(SECOND, NOW))
                        assertEquals(SessionStatus.EPISODE_ENDED, phone.session.state.value.status)
                        phone.update(pack(change.question))
                        phone.rows()
                    }
            }
        assertEquals(changes.associate { it.name to it.told() + SURE }.lines(), found.lines())
    }

    @Test
    fun anOptionThatCameIsWrittenDownWithTheTimeout() {
        Phone(named).use { phone ->
            phone.silent()
            assertEquals(listOf<Input>(Input.Timeout(FIRST, LATE)), phone.session.journal.inputs)
            // Save format 3 says it under this one name.
            assertTrue("\"option\":$LATE" in Json.encodeToString(phone.session.journal))
        }
        assertEquals(LATE, played(pack(seconds(FUSE_S, NOW)), Input.Timeout(FIRST, LATE)).settled())
    }

    @Test
    fun aQuestionThatClosedWithoutOneSaysSo() {
        Phone(closing).use { phone ->
            phone.silent()
            assertEquals(listOf<Input>(Input.Timeout(FIRST, NONE)), phone.session.journal.inputs)
        }
        assertClosed(played(named, Input.Timeout(FIRST, NONE)))
    }

    /** Journals from before do not say what came. They are read as they always were, and never refused. */
    @Test
    fun anOldJournalAsksThePack() {
        val old = Json.decodeFromString<Journal>("""{"inputs":[{"type":"timeout","interaction":0}]}""")
        assertEquals(Input.Timeout(FIRST), old.inputs.single())
        assertEquals(old, Json.decodeFromString(Json.encodeToString(old)))
        assertTrue("option" !in Json.encodeToString(old))
        assertEquals(LATE, played(named, old.inputs.single()).settled())
        assertEquals(NOW, played(pack(seconds(FUSE_S, NOW)), old.inputs.single()).settled())
        assertClosed(played(closing, old.inputs.single()))
        assertClosed(played(pack(seconds(null, null)), old.inputs.single()))
    }

    @Test
    fun anOptionThatIsGoneClosesTheQuestionAndKeepsTheEvening() {
        assertClosed(played(named, Input.Timeout(FIRST, GONE)))
    }

    /** Only the session knows what came. Whoever sends a timeout cannot choose the answer with it. */
    @Test
    fun aLiveTimeoutIsJudgedAsIfItSaidNothing() {
        for (claimed in listOf(NOW, NONE, GONE)) {
            Phone(named).use { phone ->
                phone.asked()
                phone.play(Input.Timeout(FIRST, claimed))
                assertEquals(listOf<Input>(Input.Timeout(FIRST, LATE)), phone.session.journal.inputs, "$claimed")
                assertEquals(listOf(ASKED, OVER, AFTER), phone.rows(), "$claimed")
            }
            val live = assertNotNull(Vm.apply(named, waiting(named), Input.Timeout(FIRST, claimed)).getOrNull())
            assertEquals(LATE, live.world.settled(), "$claimed")
        }
    }

    /** A replay is never refused for a clock that is gone. A live timeout is. */
    @Test
    fun aLiveTimeoutNeedsAClock() {
        Phone(named).use { phone ->
            phone.silent()
            val before = phone.session.journal
            phone.play(Input.Timeout(SECOND))
            assertNotNull(phone.session.state.value.lastRejection)
            assertEquals(before, phone.session.journal)
        }
    }

    private fun waiting(pack: EpisodePack): World = Vm.run(pack, World.start(sample().first, pack)).world

    private fun played(
        pack: EpisodePack,
        input: Input,
    ): World = assertNotNull(Vm.applyRecorded(pack, waiting(pack), input).getOrNull(), "$input").world

    private fun World.settled(): Int? = pending.attempt(FIRST).settled

    /** Closed without an answer, and the evening has gone on to the next question. */
    private fun assertClosed(world: World) {
        assertNull(world.settled())
        assertEquals(SECOND, world.pending.interaction)
    }

    private fun Map<String, Any>.lines() = entries.joinToString("\n") { (name, told) -> "$name: $told" }

    private class Change(
        val name: String,
        val before: EpisodePack,
        val question: JsonObject,
        val outcome: String?,
    ) {
        fun told() = listOfNotNull(ASKED, outcome, AFTER)
    }

    /** One phone, and an update that comes while the app is closed. */
    private class Phone(
        private var installed: EpisodePack,
    ) : AutoCloseable {
        private val packs = SamplePacks { _, _ -> ClockStory.title to installed }
        private val rig = SaveRig(AtomicStore(MemoryFileSpace()), source = packs)
        var session: TitleSession = rig.open()
            private set

        /** The first question stands there and its time runs. */
        fun asked() {
            listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat)).forEach(session::intent)
            rig.time.advance(NO_TIME)
            assertEquals(FIRST, assertNotNull(session.state.value.interaction).index)
        }

        fun silent() {
            asked()
            rig.time.advanceUntilIdle()
            assertIs<Input.Timeout>(session.journal.inputs.single())
        }

        fun play(input: Input) {
            session.intent(Intent.Play(input))
            rig.time.advanceUntilIdle()
        }

        fun update(pack: EpisodePack) {
            rig.close(session)
            installed = pack
            session = rig.open()
            rig.time.advanceUntilIdle()
        }

        fun rows(): List<String> =
            session.state.value.view
                .items(chat)
                .filterIsInstance<Item.Bubble>()
                .map { (it.body as Body.Text).text }

        override fun close() {
            rig.close(session)
            rig.close()
        }
    }

    private companion object {
        const val FUSE_S = 8
        const val FIRST = 0
        const val SECOND = 1
        const val ONCE = 1
        const val NONE = -1
        const val GONE = 7
        const val NO_TIME = 0L
        const val ASKED = "Tell me."
        const val OVER = "Too late."
        const val AFTER = "Are you sure?"
        const val SURE = "Good."

        /** One question with a clock, and one that waits, so that the evening is still running after the first. */
        fun pack(question: JsonObject): EpisodePack {
            val answers = listOf("In time.", OVER).map { OptionDef(it, outcome = listOf(line(it))) }
            val sure = listOf(OptionDef("Yes", outcome = listOf(line(SURE))))
            val questions =
                listOf(answers, sure).map {
                    InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Now?", null, it)
                }
            val ops =
                listOf(Op.Enter(chat), line(ASKED), Op.Ask(FIRST), line(AFTER), Op.Ask(SECOND), Op.Lock("End", true))
            val direction = mapOf("choice.${ops.indexOf(Op.Ask(FIRST))}" to question)
            return EpisodePack(sample().second.header, ops, questions, direction = direction).withHashes()
        }
    }
}
