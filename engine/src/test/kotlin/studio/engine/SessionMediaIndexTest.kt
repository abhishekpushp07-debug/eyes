package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.query.mediaOrigin
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Virtual clock, operation and reveal positions for one synthetic message.
internal class SessionMediaIndexTest {
    private val fixture = sample()
    private val start = World.start(fixture.first, fixture.second)
    private val sender =
        start.cast.contacts
            .first { it.id != start.player }
            .id
    private val thread =
        start.cast.threads
            .first { sender in it.members }
            .id
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(thread)),
            Op.Say(sender, Body.Media("photo")),
            Op.Say(start.player, Body.Text("Continue")),
            Op.Lock("End", true),
        )
    private val pack = EpisodePack(fixture.second.header, ops)

    @Test
    fun evenTheExactPendingVmItemCannotDiscloseItsOriginUntilTheDirectorRevealsIt() {
        val player =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, fixture.first, pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        player.use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            val item =
                session.world.threads
                    .getValue(thread)
                    .items
                    .last()
            val before = session.state.value
            assertTrue(item.seq > before.view.revealed)
            assertNull(session.mediaOrigin(thread, item))
            session.intent(Intent.Unlock(before.director.notices.single()))
            time.advanceUntilIdle()
            assertEquals(1, session.mediaOrigin(thread, item)?.operation)
        }
    }
}
