package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.query.mediaOrigin
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
            Op.Say(sender, Body.Media("photo")),
            Op.Say(sender, Body.Media("voice", seconds = 5)),
            Op.Say(start.player, Body.Text("Next")),
            Op.Lock("End", true),
        )
    private val pack = EpisodePack(fixture.second.header, ops).withHashes()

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

    @Test
    fun mediaBeforeAndAfterAnAnswerKeepTheirOriginsWhenTheSessionReopens() {
        val store = AtomicStore(MemoryFileSpace())
        val source = SamplePacks { _, _ -> fixture.first to pack }
        val expected = listOf(1, 3, 4)
        SaveRig(store, source = source).use { rig ->
            val session = rig.open()
            session.intent(Intent.SetPace(Pace.INSTANT))
            rig.time.advanceUntilIdle()
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .single(),
                ),
            )
            rig.time.advanceUntilIdle()
            assertNotNull(session.state.value.director.ready)
            session.intent(Intent.Play(Input.Send))
            rig.time.advanceUntilIdle()
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
            assertEquals(expected, session.mediaOperations())
            rig.close(session)
        }
        SaveRig(store, source = source).use { rig ->
            val session = rig.open()
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
            assertEquals(expected, session.mediaOperations())
            rig.close(session)
        }
    }

    private fun TitleSession.mediaOperations(): List<Int?> =
        state.value.view
            .items(OpContext.InThread(thread))
            .filterIsInstance<Item.Bubble>()
            .filter { it.body is Body.Media }
            .map { mediaOrigin(thread, it)?.operation }
}
