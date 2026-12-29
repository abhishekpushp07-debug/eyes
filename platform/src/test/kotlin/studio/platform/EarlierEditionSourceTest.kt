package studio.platform

import android.content.Context
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.platform.seal.TitleSeal
import studio.testkit.TestDispatchers
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A build may bring along how an episode was before, for whoever is in the middle of it. */
@RunWith(RobolectricTestRunner::class)
public class EarlierEditionSourceTest {
    private val app: Context = RuntimeEnvironment.getApplication()
    private val folder = PracticeFolder(app)
    private val today = EpisodeKey(PracticeFolder.ID, SeasonId("s1"), FIRST)
    private val tomorrow = today.copy(episode = today.episode.inc())
    private val bytes = folder.bundled("s1/e01.pack")

    private fun TestScope.source(seal: TitleSeal) =
        AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false, seal)

    @Test
    public fun anEpisodeIsFoundAsItWasOneAndTwoBuildsAgo(): Unit =
        runTest {
            folder.install(folder.plain(FIRST))
            val plain = source(TitleSeal.of(app))
            val pack = assertNotNull(plain.episode(today).getOrNull())
            val structure = pack.header.structureHash
            assertNull(plain.earlier(today, structure), "this build brings nothing along")
            for (age in listOf("1", "2")) {
                val files = folder.plain(FIRST, mapOf("earlier/$age/s1/e01/$structure.pack" to bytes))
                for ((kept, seal) in listOf(files to TitleSeal.of(app), folder.sealed(files) to folder.seal())) {
                    folder.install(kept)
                    val source = source(seal)
                    assertEquals(pack, source.earlier(today, structure))
                    assertNull(source.earlier(today, structure.reversed()))
                    assertNull(source.earlier(tomorrow, structure))
                }
            }
        }

    @Test
    public fun whatTheIndexDoesNotKnowOrWhatDoesNotFitIsNotThere(): Unit =
        runTest {
            folder.install(folder.plain(FIRST))
            val plain = source(TitleSeal.of(app))
            val structure = assertNotNull(plain.episode(today).getOrNull()).header.structureHash
            val path = "earlier/1/s1/e01/$structure.pack"
            File(app.filesDir, "titles/mini/$path").apply { parentFile?.mkdirs() }.writeBytes(bytes)
            assertNull(plain.earlier(today, structure))
            assertNull(plain.earlier(today, "../../../s1/e01"))
            val whole = folder.sealed(folder.plain(FIRST, mapOf(path to bytes)))
            folder.install(whole + (path to whole.getValue(path).reversedArray()))
            assertNull(source(folder.seal()).earlier(today, structure))
            folder.install(folder.plain(FIRST, mapOf(path to folder.bundled("s1/e02.pack"))))
            assertNull(source(TitleSeal.of(app)).earlier(today, structure), "another episode lies under this name")
        }

    /** Only words can differ between two files of one structure, and the later build has the better ones. */
    @Test
    public fun theLastBuildIsAskedBeforeTheOneBeforeIt(): Unit =
        runTest {
            folder.install(folder.plain(FIRST))
            val pack = assertNotNull(source(TitleSeal.of(app)).episode(today).getOrNull())
            val name = "s1/e01/${pack.header.structureHash}.pack"
            val other = folder.bundled("s1/e02.pack")
            folder.install(folder.plain(FIRST, mapOf("earlier/1/$name" to bytes, "earlier/2/$name" to other)))
            assertEquals(pack, source(TitleSeal.of(app)).earlier(today, pack.header.structureHash))
        }

    private companion object {
        /** The first version of the title, and its first day. */
        const val FIRST = 1
    }
}
