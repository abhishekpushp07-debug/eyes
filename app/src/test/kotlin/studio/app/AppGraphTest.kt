package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Test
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
            assertSame(graph.catalog, graph.catalog)
            assertEquals(ONE, fixture.sources.get())
            assertEquals(ZERO, fixture.accesses.get())
            assertEquals(
                MINI_ID,
                graph.catalog
                    .load()
                    .getOrNull()
                    ?.single()
                    ?.entry
                    ?.id,
            )
            assertTrue(fixture.accesses.get() > ZERO)
            assertSame(graph.loadSettings(), graph.loadSettings())
            assertSame(graph.loadSettings(), graph.settings)
        }
}

private const val ZERO = 0
private const val ONE = 1
