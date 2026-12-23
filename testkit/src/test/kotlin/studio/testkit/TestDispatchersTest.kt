package studio.testkit

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val IO_DELAY_MS = 1_000L

class TestDispatchersTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun oneClockDrivesTheActorFileWorkAndUi() =
        runTest {
            val fixture = TestDispatchers(testScheduler)
            val contexts = fixture.dispatchers
            val events = mutableListOf<String>()
            launch(contexts.default) {
                events.add("actor")
                withContext(contexts.io) {
                    delay(IO_DELAY_MS)
                    events.add("read")
                }
                withContext(contexts.main) { events.add("render") }
            }
            assertTrue(events.isEmpty())
            fixture.scheduler.runCurrent()
            assertEquals(listOf("actor"), events)
            fixture.scheduler.advanceUntilIdle()
            assertEquals(listOf("actor", "read", "render"), events)
            assertEquals(IO_DELAY_MS, testScheduler.currentTime)
        }
}
