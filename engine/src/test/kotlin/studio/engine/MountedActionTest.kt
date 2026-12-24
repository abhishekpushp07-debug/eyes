package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Exercise the two taps on the same rendered frame separately from the direct action route. */
internal class MountedActionTest {
    @Test
    fun mountedPageAcceptsTheCurrentActionOnlyOnceWhileMyLineWaits() {
        val route = mutableListOf<Input>()
        val driver = EngineDriver.forTitle(referenceId) { _, input -> input?.let(route::add) }
        driver.start(FIRST)
        driver.runPolicy(FirstRight)
        val fixture = driver.fixture
        val index = fixture.second.interactions.indexOfFirst { it.present == Presentation.ACTION }
        val target =
            fixture.second.interactions[index]
                .options
                .first()
                .targets
                .filterIsInstance<Target.Thread>()
                .single()
        val other = OpContext.InThread(target.id)
        fixture.sessionClock().use { time ->
            val session = time.director
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.followNotices()
            time.followUntilOffered(route, index)
            val waiting = assertNotNull(session.state.value.director.ready).context
            assertTrue(waiting != other)
            time.perform(Intent.Focus(null))
            time.perform(Intent.Focus(other))
            assertEquals(DirectorMode.WAITING_FOCUS, session.state.value.director.mode)
            val before =
                session.state.value.view
                    .items(other)
                    .size
            time.submitOnce(index, target)
            val view = session.state.value.view
            assertEquals(before + REPLY_ITEMS, view.items(other).size)
            val pin = PinId("P03")
            assertTrue(pin in view.offers)
            time.perform(Intent.Play(Input.PinIt(pin)))
            assertTrue(pin in session.world.inventory)
            time.perform(Intent.Focus(waiting))
            assertNotNull(session.state.value.director.ready)
        }
    }

    private fun SessionClock.followUntilOffered(
        route: List<Input>,
        index: Int,
    ) {
        for (input in route) {
            if (index in director.world.pending.optional) break
            perform(Intent.Play(input))
            followNotices()
        }
    }

    private fun SessionClock.submitOnce(
        index: Int,
        target: Target.Thread,
    ) {
        val frame = director.state.value
        val accepted = mutableListOf<Boolean>()
        val input = Input.Submit(index, target)
        director.playFrom(frame, input) { ok, _ -> accepted.add(ok) }
        director.playFrom(frame, input) { ok, _ -> accepted.add(ok) }
        advanceUntilIdle()
        assertEquals(listOf(true, false), accepted)
    }

    private companion object {
        const val FIRST = 1
        const val REPLY_ITEMS = 2
    }
}
