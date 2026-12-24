package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.catalog
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.testkit.Fixtures
import studio.testkit.TestDispatchers
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class BundledCatalogTest {
    @Test
    fun freshInstallationDiscoversExactlyTheCompiledTitles() =
        runTest {
            val root = Fixtures.repoRoot().resolve("build/titles")
            val expected =
                Files.newDirectoryStream(root).use { paths ->
                    paths
                        .filter { Files.isRegularFile(it.resolve("title.pack")) }
                        .map { it.fileName.toString() }
                        .sorted()
                        .map(::TitleId)
                }
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val source = AssetPackSource(RuntimeEnvironment.getApplication(), dispatchers, release = false)
            assertEquals(expected, source.titles())
            val catalog = assertNotNull(source.catalog().getOrNull())
            assertEquals(expected, catalog.map { it.id })
        }
}
