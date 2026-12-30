package studio.engine.director

import studio.engine.CheckedVm
import studio.engine.HandOverStory
import studio.engine.referenceId
import studio.engine.sample
import studio.engine.world.World
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a question still lies over although he cannot have read it, and what it waits for although nothing is left to read. */
@Suppress("MagicNumber") // Rows are counted from one.
internal class ReadOnGapsTest {
    private val title = sample(referenceId).first
    private val header = sample(referenceId).second.header
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val other =
        title.cast.contacts
            .first {
                it.kind != ContactKind.ME && it.id in
                    title.cast.threads
                        .first()
                        .members
            }.id
    private val words = PacingMath(title.manifest.pacing, title.cast)

    @Test
    fun aCardOfSeveralBeatsInAChatIsReadToItsEnd() {
        val beats = listOf(LONG, LONG, SHORT)
        play(title, listOf(Op.Enter(chat), Op.Narrate(beats))) { time ->
            time.director.focus(chat)
            val state = time.director.state
            while (state.value.threadBeats == null && state.value.revealed == 0) time.advance(STEP)
            val first = time.nowMs
            while (state.value.revealed == 0) time.advance(STEP)
            val readBy = state.value.readUntilMs
            assertTrue(readBy >= first + beats.sumOf(words::readingFor), "read by $readBy, begun at $first")
        }
    }

    @Test
    fun whoTurnsToInstantDoesNotWaitAtTheOldPace() {
        play(title, listOf(Op.Enter(chat), line(LONG), line(SHORT))) { time ->
            time.director.focus(chat)
            while (time.director.state.value.revealed < 1) time.advance(STEP)
            time.director.setPace(Pace.INSTANT)
            time.advanceUntilIdle()
            val state = time.director.state.value
            assertEquals(2 to DirectorMode.IDLE, state.revealed to state.mode)
            assertEquals(0, state.readUntilMs)
        }
    }

    /** The own case of phases with several phones: he takes one up, opens the chat, and a question asks about what came. */
    @Test
    fun whatCameWhileThePhoneLayAwayIsReadBeforeTheSheetComes() {
        val story = HandOverStory()
        val whole = story.story(tail = listOf(Op.Ask(0), Op.Lock("End", true)))
        val pack = EpisodePack(whole.header, whole.ops, listOf(ask)).withTables(whole.tables)
        play(story.fixture.first, pack) { time ->
            time.director.focus(story.old)
            time.advanceUntilIdle()
            assertTrue(time.director.state.value.locked)
            time.director.unlock()
            time.director.focus(story.one)
            val opened = time.nowMs
            while (time.director.state.value.mode != DirectorMode.IDLE || time.nowMs == opened) time.advance(STEP)
            val state = time.director.state.value
            assertEquals(DirectorMode.IDLE to story.one, state.mode to state.focus)
            val came = listOf("Are you there", "Good").sumOf(words::readingFor)
            assertTrue(state.readUntilMs >= opened + came, "${state.readUntilMs} of $opened and $came")
        }
    }

    private val ask =
        InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "?", null, listOf(OptionDef("Yes")))

    private fun line(text: String) = Op.Say(other, Body.Text(text))

    private fun play(
        title: TitlePack,
        ops: List<Op>,
        check: (VirtualDirector<RevealLoop, DirectorState>) -> Unit,
    ) = play(title, EpisodePack(header, ops + listOf(Op.Ask(0), Op.Lock("Finish", true)), listOf(ask)), check)

    private fun play(
        title: TitlePack,
        pack: EpisodePack,
        check: (VirtualDirector<RevealLoop, DirectorState>) -> Unit,
    ) = VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) }, { it.state })
        .use {
            it.director.onStep(CheckedVm.run(pack, World.start(title, pack)))
            check(it)
        }

    private companion object {
        const val STEP = 1L
        const val SHORT = "Look at it."
        const val LONG = "The bill says ten past nine and the gate was shut at nine, so one of the two is wrong."
    }
}
