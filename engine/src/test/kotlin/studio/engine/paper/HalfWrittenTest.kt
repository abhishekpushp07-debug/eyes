package studio.engine.paper

import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.paper.Desk.andThen
import studio.engine.paper.StatementReader.Writing
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.ir.OptionDef
import studio.script.model.story.Statement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class HalfWrittenTest {
    private val store = AtomicStore(MemoryFileSpace())
    private val desk = Desk.episode().run { first to second.withHashes() }

    private fun atTheDesk(check: SaveRig.(TitleSession) -> Unit) =
        SaveRig(store, desk.first.manifest.id, SamplePacks { _, _ -> desk }).use { rig ->
            val session = rig.open()
            rig.tell(session, Intent.SetPace(Pace.INSTANT))
            rig.sitDown(session)
            rig.check(session)
        }

    private fun SaveRig.sitDown(session: TitleSession) {
        tell(session, Intent.Unlock())
        tell(session, Intent.Focus(Desk.room))
    }

    private fun SaveRig.tell(
        session: TitleSession,
        intent: Intent,
    ) {
        session.intent(intent)
        time.advanceUntilIdle()
    }

    private val TitleSession.writing: Writing? get() = StatementReader(this).open(state.value)

    private val TitleSession.picked: List<String>? get() = writing?.page?.picked

    private fun TitleSession.keeping(
        vararg clauses: Int,
        ask: Int = ASK,
        late: Long = 0,
    ): Intent.Write {
        val page = clauses.fold(assertNotNull(writing).page, Composition::write)
        return Intent.Write(state.value.playback - late, ask, page)
    }

    @Test
    fun aPhoneThatDiesInTheMiddleOfASentenceLosesNoSentence() {
        // The first one is never closed: nobody says goodbye to a phone that runs empty.
        atTheDesk { session ->
            tell(session, session.keeping(MONDAY))
            tell(session, session.keeping(KNEW))
        }
        atTheDesk { session ->
            assertEquals(listOf("monday", "knew"), session.picked)
            assertEquals(emptyList(), session.journal.inputs)
            close(session)
        }
        atTheDesk { assertEquals(listOf("monday", "knew"), it.picked) }
    }

    @Test
    fun aLateTouchOrAnotherQuestionChangesNothing() =
        atTheDesk { session ->
            tell(session, session.keeping(MONDAY))
            tell(session, session.keeping(TUESDAY, late = ONE))
            tell(session, session.keeping(TUESDAY, ask = ASK.inc()))
            assertEquals(listOf("monday"), session.picked)
        }

    @Test
    fun onlyThePageOfTheOpenQuestionIsKept() {
        val other = Desk.form.copy(at = Desk.next, pen = false)
        val (title, pack) = desk.andThen(other, OptionDef("Any page"))
        val world = Vm.run(pack, World.start(title, pack)).world
        val frame = SessionState(RevealedWorld(world, world.seq, pack), DirectorState(), SessionStatus.PLAYING)

        fun SessionState.kept(
            form: Statement,
            ask: Int = if (form.at == Desk.next) ASK.inc() else ASK,
        ) = withWriting(Intent.Write(playback, ask, Composition.of(form).write(MONDAY)))?.player?.writing?.picked
        assertEquals<List<String>?>(listOf("monday"), frame.kept(Desk.form))
        assertNull(frame.kept(other), "the next question is not open yet")
        assertNull(frame.kept(other, ask = ASK), "a page of another form")
        assertNull(frame.copy(status = SessionStatus.FAULTED).kept(Desk.form), "nobody plays any more")
    }

    @Test
    fun aNewBeginningHasACleanSheet() =
        atTheDesk { session ->
            tell(session, session.keeping(MONDAY))
            val before = session.state.value.playback
            // Only the title page may begin again.
            tell(session, Intent.View(ViewState(route = "title")))
            tell(session, Intent.RestartEpisode)
            sitDown(session)
            assertNotEquals(before, session.state.value.playback)
            assertEquals(emptyList(), session.picked)
            assertNull(session.state.value.viewState.player.writing)
        }

    private companion object {
        const val ASK = 0
        const val ONE = 1L
        const val TUESDAY = 0
        const val MONDAY = 1
        const val KNEW = 3
    }
}
