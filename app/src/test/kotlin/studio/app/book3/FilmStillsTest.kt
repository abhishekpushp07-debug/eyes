package studio.app.book3

import android.app.Application
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.kernel.AppDispatchers
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.story.FilmTable
import studio.script.model.story.WallTable
import studio.testkit.Fixtures
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The compiled story with the wall, put where a delivered title lies and read as the phone reads it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Nothing left over, and the first episode.
internal class FilmStillsTest {
    private val folder = Fixtures.repoRoot().resolve("build/titles/p54").toFile()
    private val id = assertNotNull(TitleId.of("p54").getOrNull())
    private val title = assertNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())
    private val app = RuntimeEnvironment.getApplication()
    private val packs = AssetPackSource(app, dispatchers(), release = false)
    private val stills = FilmStills(BenchFiles(title, packs, Dispatchers.IO), Dispatchers.IO)

    @Before
    fun deliver() {
        folder.copyRecursively(File(app.filesDir, "titles/p54"))
    }

    @Test
    fun everyStillOfAStripBeginsOnAWholePixel() =
        runBlocking {
            val films = assertNotNull(FilmTable.TABLE.of(episode())).films
            assertTrue(films.isNotEmpty())
            for (film in films) {
                val sheet = assertNotNull(stills.read(film.stills.strip.sheet), film.id.value)
                val strip = film.stills.strip
                assertEquals(0 to 0, sheet.width % strip.columns to sheet.height % strip.rows)
                val (wide, high) = sheet.width / strip.columns to sheet.height / strip.rows
                assertEquals(wide * film.size.height, high * film.size.width, "a still is as wide as its film")
                assertNotNull(stills.read(film.stills.poster))
            }
        }

    @Test
    fun anEmptyViewIsThereAndAnotherNameIsNothing() =
        runBlocking {
            val walls = assertNotNull(WallTable.TABLE.of(episode())).walls
            for (feed in walls.flatMap { it.feeds }) assertNotNull(stills.read(feed.camera.quiet), feed.id)
            assertNull(stills.read(AssetId("nowhere")))
        }

    /** The others of the app are brought to the size of the window. A strip would then begin between two pixels. */
    @Test
    fun everyPictureComesInTheSizeOfItsFile() =
        runBlocking {
            for (name in listOf("street-poster", "street-strip", "yard-quiet")) {
                val file = Fixtures.repoRoot().resolve("titles/_fixtures/p54/assets/img/e1/$name.webp")
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.toString(), size)
                val still = assertNotNull(stills.read(AssetId(name)), name)
                assertEquals(size.outWidth to size.outHeight, still.width to still.height, name)
            }
        }

    @Test
    fun aBrokenFileAndAFileThatIsNoPictureAreNothing() =
        runBlocking {
            for ((name, change) in listOf<Pair<String, (ByteArray) -> ByteArray>>(
                "street-poster" to { it.copyOf(it.size / 2) },
                "yard-poster" to { bytes -> bytes.also { it[it.size / 2] = it[it.size / 2].inc() } },
                "store-quiet" to { ByteArray(0) },
            )) {
                val file = File(app.filesDir, "titles/p54/assets/${title.assets.getValue(name)}")
                file.writeBytes(change(file.readBytes()))
                assertNull(stills.read(AssetId(name)), name)
            }
            assertNull(stills.read(AssetId("street")), "a film is no picture")
            assertNotNull(stills.read(AssetId("yard-quiet")), "one broken file spoils no other")
        }

    /** An update may put another picture under the same name while the old story is still open. */
    @Test
    fun aPictureThatIsNotTheOneOfThisTitleIsNothing() =
        runBlocking {
            val told = title.assets + ("street-poster" to title.assets.getValue("yard-poster"))
            val files = BenchFiles(title.copy(assets = told), packs, Dispatchers.IO)
            assertNull(FilmStills(files, Dispatchers.IO).read(AssetId("street-poster")))
            assertNotNull(FilmStills(files, Dispatchers.IO).read(AssetId("yard-poster")))
        }

    private fun dispatchers() = Dispatchers.IO.let { AppDispatchers(it, it, it) }

    private fun episode(): EpisodePack {
        val expected = PackExpectation(id, SeasonId("s1"), 1, title.cast)
        return assertNotNull(PackReader.read(folder.resolve("s1/e01.pack").readBytes(), expected).getOrNull())
    }
}
