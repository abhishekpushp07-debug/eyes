package studio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.director.DirectorMode
import studio.engine.session.SessionStatus
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class SessionHolderTest {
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
            Unit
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
