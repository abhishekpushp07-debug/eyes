package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.catalog
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.testkit.Fixtures
import studio.testkit.TestDispatchers
import studio.ui.hub.HubProgress
import studio.ui.hub.HubState
import studio.ui.hub.HubTitle
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class HubCatalogDatesTest {
    @Test
    fun startupCatalogExposesOnlyTheReachedPrefix() =
        runTest {
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val packs = AssetPackSource(RuntimeEnvironment.getApplication(), dispatchers, release = false)
            installCatalog(MINI_ID)
            val catalog = assertNotNull(packs.catalog().getOrNull())
            val ready = assertIs<HubState.Ready>(HubBridge(packs, Outcome.Ok(catalog)).load())
            val title = ready.titles.single { it.id == MINI_ID }
            assertEquals(setOf(title.episodes.first().id), title.dates.keys)
            val current = HubTitle(title.entry, HubProgress(currentEpisode = SECOND)).withDates(packs)
            assertEquals(current.episodes.take(SECOND).map { it.id }.toSet(), current.dates.keys)
        }

    /** Install only catalog data. The hub must display dates even without an episode file. */
    private fun installCatalog(id: TitleId) {
        val directory = File(RuntimeEnvironment.getApplication().filesDir, "titles/${id.value}")
        directory.mkdirs()
        for (file in listOf("index.json", "title.pack", "catalog.days")) {
            File(directory, file).writeBytes(Fixtures.bytes("build/titles/${id.value}/$file"))
        }
    }

    private companion object {
        const val SECOND = 2
    }
}
