package studio.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class SessionHolderTest {
    @Test
    fun closingAfterAChoiceFlushesTheAcceptedInput() =
        runTest {
            val fixture = TestGraph(TestDispatchers(testScheduler), ChoicePacks())
            val holder = SessionHolder(fixture.graph, this)
            val store = fixture.graph.store(MINI_ID)
            try {
                holder.start()
                val session = assertIs<BootResult.Ready>(holder.open(MINI_ID)).session
                session.intent(Intent.SetPace(Pace.INSTANT))
                session.state.first { it.interaction != null }
                assertTrue(session.flush())
                val before = assertNotNull(store.load().getOrNull()?.current).journal.inputs
                val prompt = session.state.value
                val interaction = assertNotNull(prompt.interaction)
                val choice = Input.Choose(interaction.index, interaction.options.single().index)
                val accepted = CompletableDeferred<Boolean>()
                session.playFrom(prompt, choice) { played, _ -> accepted.complete(played) }
                holder.close()
                assertTrue(accepted.await())
                assertEquals(before + choice, assertNotNull(store.load().getOrNull()?.current).journal.inputs)
            } finally {
                holder.close()
            }
        }

    @Test
    fun stoppingWhileThePackOpensLeavesTheNewReaderPaused() =
        runTest {
            val entered = CompletableDeferred<Unit>()
            val allow = CompletableDeferred<Unit>()
            val ready = TestPacks()
            val packs =
                object : PackSource by ready {
                    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
                        entered.complete(Unit)
                        allow.await()
                        return ready.episode(key)
                    }
                }
            val holder = SessionHolder(TestGraph(TestDispatchers(testScheduler), packs).graph, this)
            try {
                holder.start()
                val opening = async { holder.open(MINI_ID) }
                entered.await()
                val stopping = async { holder.stop() }
                testScheduler.runCurrent()
                assertFalse(stopping.isCompleted)
                allow.complete(Unit)
                val session = assertIs<BootResult.Ready>(opening.await()).session
                assertTrue(stopping.await())
                assertEquals(DirectorMode.PAUSED, session.state.value.director.mode)
            } finally {
                allow.complete(Unit)
                holder.close()
            }
        }

    @Test
    fun hubActionsCannotReplaceALiveReader() =
        runTest {
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, TestPacks())
            val holder = SessionHolder(fixture.graph, this)
            val slot = fixture.graph.store(MINI_ID)
            try {
                val session = assertIs<BootResult.Ready>(holder.open(MINI_ID)).session
                assertTrue(session.flush())
                assertFalse(holder.reset(MINI_ID))
                assertFalse(holder.restart(MINI_ID))
                assertTrue(slot.exists())
                assertEquals(SessionStatus.PLAYING, session.state.value.status)
            } finally {
                holder.close()
            }
            assertTrue(holder.restart(MINI_ID))
            assertTrue(holder.reset(MINI_ID))
            assertFalse(slot.exists())
        }

    @Test
    fun foregroundFollowsTheActivity() =
        runTest {
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, TestPacks())
            val holder = SessionHolder(fixture.graph, this)
            try {
                val session = assertIs<BootResult.Ready>(holder.open(MINI_ID)).session
                assertEquals(DirectorMode.PAUSED, session.state.value.director.mode)
                holder.start()
                session.state.first { it.director.mode != DirectorMode.PAUSED }
                assertTrue(holder.stop())
                assertEquals(DirectorMode.PAUSED, session.state.value.director.mode)
                holder.start()
                session.state.first { it.director.mode != DirectorMode.PAUSED }
            } finally {
                holder.close()
            }
        }

    @Test
    fun previousReaderIsGoneBeforeTheNextPackStarts() =
        runTest {
            val second = referenceId()
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, TestPacks(listOf(MINI_ID, second)))
            val parent = Job(coroutineContext.job)
            val owner = CoroutineScope(coroutineContext + parent)
            val holder = SessionHolder(fixture.graph, owner)
            try {
                val first = assertIs<BootResult.Ready>(holder.open(MINI_ID)).session
                val lease = parent.children.single()
                assertTrue(lease.isActive)
                val result =
                    holder.open(second) {
                        assertTrue(lease.isCancelled && lease.isCompleted)
                        assertEquals(SessionStatus.CLOSED, first.state.value.status)
                        assertEquals(
                            MINI_ID,
                            fixture.graph
                                .store(MINI_ID)
                                .load()
                                .getOrNull()
                                ?.titleId,
                        )
                    }
                assertEquals(second, assertIs<BootResult.Ready>(result).pack.manifest.id)
            } finally {
                holder.close()
                owner.cancel()
            }
        }
}

private class ChoicePacks(
    private val source: TestPacks = TestPacks(),
) : PackSource by source {
    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
        source.episode(key).map { base ->
            val question =
                InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Choose", null, listOf(OptionDef("Yes")))
            val ops = listOf(Op.Enter(OpContext.InScene), Op.Ask(FIRST), Op.Ask(SECOND), Op.Lock("End", true))
            EpisodePack(base.header, ops, listOf(question, question))
        }
}

private const val FIRST = 0
private const val SECOND = 1
