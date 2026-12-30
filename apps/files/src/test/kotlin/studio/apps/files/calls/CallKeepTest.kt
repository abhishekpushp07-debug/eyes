package studio.apps.files.calls

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.launch
import studio.apps.files.playing
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The paper in a phone that is being played, with the one save the notebook and the line read from. */
internal class CallKeepTest {
    @Test
    fun fourRowsAreKeptInOneActAndLetGoInAnother() =
        callTitle.playing(callPack).use { run ->
            val paper = sixtyCalls
            run.director.intent(Intent.Focus(inFiles))
            run.advanceUntilIdle()
            val touched = persistentListOf(Cell(LAST, NUMBER_CELL))
            val state = { CallState(touched, paper.kept(run.kept())) }
            run.act(CallAct.Keep(persistentListOf(paper.target(LAST))))
            assertEquals(persistentSetOf(LAST), paper.kept(run.kept()))
            run.act(assertNotNull(paper.keepLeft(state())))
            assertEquals(setOf("7", "18", "41", "59"), run.kept().map { "${it.number}" }.toSet())
            run.act(assertNotNull(paper.keepLeft(state())))
            assertEquals(emptyList(), run.kept())
        }

    private fun VirtualDirector<TitleSession, SessionState>.kept() = director.state.value.viewState.player.rowPins

    private fun VirtualDirector<TitleSession, SessionState>.act(act: CallAct.Keep) {
        scope.launch { director.keep(act) }
        advanceUntilIdle()
    }
}
