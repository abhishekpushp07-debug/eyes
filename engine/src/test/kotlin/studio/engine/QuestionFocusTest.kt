package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.script.model.ContactKind
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class QuestionFocusTest {
    @Test
    fun everyBlockingQuestionFollowsItsChatAcrossTheWholeSeason() {
        val route = mutableListOf<Input>()
        val driver = EngineDriver.forTitle(referenceId) { _, input -> input?.let(route::add) }
        var carry = Carry()
        for (episode in FIRST..LAST) {
            route.clear()
            driver.start(episode)
            driver.runPolicy(FirstRight)
            driver.fixture.sessionClock(carry).use { time ->
                time.perform(Intent.SetPace(Pace.INSTANT))
                if (episode == OPENING_QUESTION) {
                    val screen = time.director.state.value.director
                    assertTrue(screen.locked && screen.notices.isNotEmpty())
                }
                for (input in route) {
                    time.followAndCheck()
                    time.perform(Intent.Play(input))
                }
                time.followAndCheck()
                assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status, "Episode $episode")
                carry = assertNotNull(time.director.world.result).carry
            }
        }
    }

    private fun SessionClock.followAndCheck() {
        val world = director.world
        val me =
            world.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        while (director.state.value.director.mode == DirectorMode.WAITING_FOCUS) {
            val screen = director.state.value.director
            val notice = screen.notices.last()
            assertTrue(screen.notices.none { it.sender == me })
            assertTrue(notice.preview.isNotBlank(), "Empty notice at item ${screen.revealed}")
            perform(if (screen.locked) Intent.Unlock(notice) else Intent.Focus(notice.context))
        }
        if (world.pending.interaction == null && world.pending.page == null) return
        val state = director.state.value
        val context = world.context
        if (world.pending.interaction != null) assertEquals(context, assertNotNull(state.interaction).context)
        if (context != OpContext.InScene) {
            assertTrue(!state.director.locked)
            assertEquals(context, state.director.focus)
        }
    }

    private companion object {
        const val FIRST = 1
        const val OPENING_QUESTION = 3
        const val LAST = 6
    }
}
