package studio.ui.hub

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.kernel.TitleId
import java.io.IOException
import kotlin.test.assertEquals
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

    private class Shelf : HubSource {
        var unavailable = false
        var item = sampleTitle(progress = ongoing)
        val other = sampleTitle("Weather")

        override suspend fun load(): HubState {
            if (unavailable) throw IOException()
            return HubState.Ready(persistentListOf(item, other))
        }

        override suspend fun restartEpisode(id: TitleId): Boolean {
            if (id != item.id) return false
            item = item.copy(progress = item.progress.copy(fraction = EMPTY))
            return true
        }

        override suspend fun reset(id: TitleId): Boolean {
            if (id != item.id) return false
            item = item.copy(progress = HubProgress())
            return true
        }
    }
}

private const val EMPTY = 0.0
