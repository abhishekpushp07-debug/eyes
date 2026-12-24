from pathlib import Path
import shutil
root=Path('../final13')
base=Path('reach/date')
dest=Path('reach/date-integrated')
shutil.copytree(base,dest,dirs_exist_ok=True)
bridge=Path('app/src/hub/kotlin/studio/app/HubBridge.kt')
test=Path('app/src/hubTest/kotlin/studio/app/HubCatalogDatesTest.kt')
s=(root/bridge).read_text()
s=s.replace('import kotlinx.collections.immutable.toPersistentList','import kotlinx.collections.immutable.toPersistentList\nimport kotlinx.collections.immutable.toPersistentMap').replace('import studio.platform.Quality','import studio.platform.AssetPackSource\nimport studio.platform.Quality')
s=s.replace('    initial: Outcome<PersistentList<CatalogItem>>? = null,','    initial: Outcome<PersistentList<CatalogItem>>? = null,\n    private val source: AssetPackSource? = null,')
s=s.replace('                HubTitle(item.entry, progress)','''                val title = HubTitle(item.entry, progress)
                val days = source?.episodeDates(item.entry, title.reached).orEmpty()
                if (days.isEmpty()) title else title.copy(dates = days.toPersistentMap())''')
s=s.replace('    HubBridge(graph.catalog, graph.settings, ::restart, ::reset, startup.catalog)','''    HubBridge(graph.catalog, graph.settings, ::restart, ::reset, startup.catalog, graph.packs as? AssetPackSource)''')
(dest/bridge).write_text(s)
(dest/test).write_text('''package studio.app

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.Progress
import studio.kernel.Outcome
import studio.platform.AssetPackSource
import studio.testkit.TestDispatchers
import studio.ui.hub.HubState
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class HubCatalogDatesTest {
    @Test
    fun startupCatalogRevealsOnlyReachedDatesAndRefreshDropsStaleProgress() =
        runTest {
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val packs = AssetPackSource(RuntimeEnvironment.getApplication(), dispatchers, release = false)
            val graph = TestGraph(dispatchers, packs).graph
            val host = RootHost(graph, backgroundScope, null)
            val startup = Startup(graph).load(null)
            val entries = assertNotNull(startup.catalog.getOrNull())
            val item = entries.first { it.entry.id == referenceId() }
            val first = assertIs<HubState.Ready>(host.hubSource(startup).load()).titles.first { it.id == item.entry.id }
            assertTrue(first.episodes.size > SECOND)
            assertEquals(setOf(first.episodes.first().id), first.dates.keys)

            val progress = Progress(currentEpisode = SECOND, finishedEpisodes = FIRST)
            val advanced = persistentListOf(item.copy(progress = progress))
            val bridge = host.hubSource(StartupData(Outcome.Ok(advanced), null))
            val current = assertIs<HubState.Ready>(bridge.load()).titles.single()
            assertEquals(current.episodes.take(SECOND).map { it.id }.toSet(), current.dates.keys)
            val reset = assertIs<HubState.Ready>(bridge.load()).titles.first { it.id == item.entry.id }
            assertEquals(first.dates, reset.dates)
        }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
    }
}
''')
