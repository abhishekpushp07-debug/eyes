package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Gate
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class GatedInteractionTest {
    @Test
    fun gateConcealsAnImmediateChoiceWithNoPrecedingItems() {
        val (title, base) = sample()
        val pack = EpisodePack(base.header, listOf(Op.Ask(CHOICE)), base.interactions)
        val gate = Gate(DEADLINE, "Scheduled")
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher, gate = gate)
            },
            { it.state },
        ).use { v ->
            val session = v.director
            session.intent(Intent.Unlock())
            v.advance(NOW)
            assertNotNull(session.state.value.director.gate)
            assertNull(session.state.value.interaction)
            assertNull(session.state.value.view.interaction)
            session.intent(Intent.ClearGate)
            v.advance(NOW)
            assertNull(session.state.value.director.gate)
            assertNotNull(session.state.value.interaction)
        }
    }

    private companion object {
        const val NOW = 0L
        const val CHOICE = 0
        const val DEADLINE = 60_000L
    }
}
