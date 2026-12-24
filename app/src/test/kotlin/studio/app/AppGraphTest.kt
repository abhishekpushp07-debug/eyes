package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.session.catalog
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class AppGraphTest {
    @Test
    fun constructionDoesNoIOAndEachLoaderIsCreatedOnce() =
        runTest {
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, TestPacks())
            val graph = fixture.graph
            assertEquals(ZERO, fixture.accesses.get())
            assertEquals(ZERO, fixture.sources.get())
            assertSame(graph.cache, graph.cache)
            assertSame(graph.packs, graph.packs)
            assertEquals(ONE, fixture.sources.get())
            assertEquals(
                MINI_ID,
                graph.packs
                    .catalog()
                    .getOrNull()
                    ?.single()
                    ?.id,
            )
            assertTrue(fixture.accesses.get() > ZERO)
        }
}

private const val ZERO = 0
private const val ONE = 1
