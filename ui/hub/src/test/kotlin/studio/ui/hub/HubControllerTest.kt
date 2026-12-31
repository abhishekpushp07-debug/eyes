package studio.ui.hub

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.kernel.TitleId
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

internal class HubControllerTest {
    @Test
    fun openingIsLatchedUntilTheHostReturns() =
        runTest {
            val source = Shelf()
            val opens = mutableListOf<TitleId>()
            val hub = HubController(this, source) { opens.add(it) }
            testScheduler.runCurrent()
            val id = source.item.id
            hub.open(id)
            hub.open(id)
            assertEquals(listOf(id), opens)
            hub.returned()
            testScheduler.runCurrent()
            hub.open(id)
            assertEquals(listOf(id, id), opens)
        }

    /** Going on and playing again lie on one page. A second touch opens nothing behind the first. */
    @Test
    fun twoWaysIntoATitleShareOneTouch() =
        runTest {
            val source = Shelf()
            val ways = mutableListOf<String>()
            val hub = HubController(this, source) { ways += "on" }
            testScheduler.runCurrent()
            val id = source.item.id
            hub.open(id) { ways += "again" }
            hub.open(id)
            assertEquals(listOf("again"), ways)
            hub.returned()
            testScheduler.runCurrent()
            hub.open(id)
            assertEquals(listOf("again", "on"), ways)
        }

    @Test
    fun returningWaitsForPendingWritesAndPublishesOneFreshReadBeforeReopening() =
        runTest {
            val source = Shelf()
            val opens = mutableListOf<TitleId>()
            val hub = HubController(this, source) { opens.add(it) }
            testScheduler.runCurrent()
            val id = source.item.id
            hub.open(id)
            val gate = CompletableDeferred<Unit>()
            var reads = NO_READS
            source.beforeRead = {
                reads++
                gate.await()
            }
            hub.reset(id)
            val returning = launch { hub.returnToLibrary() }
            testScheduler.runCurrent()
            assertEquals(RESET_READS, reads)
            assertFalse(returning.isCompleted)
            hub.open(id)
            assertEquals(listOf(id), opens)
            gate.complete(Unit)
            returning.join()
            assertEquals(RESET_AND_RETURN_READS, reads)
            assertNull(assertIs<HubState.Ready>(hub.state.value).resume)
            hub.open(id)
            assertEquals(listOf(id, id), opens)
        }

    @Test
    fun restartKeepsPreviousEpisodesAndResetReloadsTheCatalog() =
        runTest {
            val source = Shelf()
            val hub = HubController(this, source) {}
            testScheduler.runCurrent()
            hub.restartEpisode(source.item.id)
            testScheduler.runCurrent()
            val current = assertIs<HubState.Ready>(hub.state.value).titles.first()
            assertEquals(ongoing.finishedEpisodes, current.progress.finishedEpisodes)
            assertEquals(EMPTY, current.progress.fraction)
            hub.reset(source.item.id)
            testScheduler.runCurrent()
            val fresh = assertIs<HubState.Ready>(hub.state.value)
            assertNull(fresh.resume)
            assertEquals(HubProgress(), fresh.titles.first().progress)
            assertEquals(source.other, fresh.titles.last())
        }

    @Test
    fun failedCatalogIsRetriableAndNeverPretendsThereAreZeroInstalledTitles() =
        runTest {
            val source = Shelf().apply { unavailable = true }
            val hub = HubController(this, source) { error("No opening while the catalog is unavailable") }
            testScheduler.runCurrent()
            assertEquals(HubState.Error, hub.state.value)
            hub.open(source.item.id)
            source.unavailable = false
            hub.refresh()
            testScheduler.runCurrent()
            val loaded = assertIs<HubState.Ready>(hub.state.value)
            assertEquals(source.item, loaded.resume)
        }

    @Test
    fun aRefusedProgressChangeReloadsTheShelfAndReportsOnce() =
        runTest {
            val source = Shelf().apply { refuseChanges = true }
            val hub = HubController(this, source) {}
            testScheduler.runCurrent()
            val ready = assertIs<HubState.Ready>(hub.state.value)
            val failures = mutableListOf<String>()
            backgroundScope.launch { hub.changeFailures.collect { failures += it } }
            var rereads = NO_READS
            source.beforeRead = { rereads++ }

            hub.restartEpisode(source.item.id)
            testScheduler.runCurrent()
            assertEquals(ready, hub.state.value)
            assertEquals(listOf("The episode couldn't be restarted. Nothing was changed."), failures)

            hub.reset(source.item.id)
            testScheduler.runCurrent()
            assertEquals(ready, hub.state.value)
            assertEquals("Progress couldn't be reset. Nothing was changed.", failures.last())
            assertEquals(RESET_AND_RETURN_READS, rereads)
            assertEquals(RESET_AND_RETURN_READS, failures.size)
        }

    private class Shelf : HubSource {
        var unavailable = false
        var refuseChanges = false
        var beforeRead: suspend () -> Unit = {}
        var item = sampleTitle(progress = ongoing)
        val other = sampleTitle("Weather")

        override suspend fun load(): HubState {
            beforeRead()
            if (unavailable) throw IOException()
            return HubState.Ready(persistentListOf(item, other))
        }

        override suspend fun restartEpisode(id: TitleId): Boolean {
            if (refuseChanges || id != item.id) return false
            item = item.copy(progress = item.progress.copy(fraction = EMPTY))
            return true
        }

        override suspend fun reset(id: TitleId): Boolean {
            if (refuseChanges) throw IOException()
            if (id != item.id) return false
            item = item.copy(progress = HubProgress())
            return true
        }
    }
}

private const val EMPTY = 0.0
private const val NO_READS = 0
private const val RESET_READS = 1
private const val RESET_AND_RETURN_READS = 2
