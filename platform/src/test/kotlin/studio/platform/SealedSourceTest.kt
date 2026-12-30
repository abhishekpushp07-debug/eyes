package studio.platform

import android.content.Context
import android.content.res.AssetManager
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import studio.engine.world.EpisodeKey
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.platform.seal.TitleSeal
import studio.script.model.seal.BrokenSeal
import studio.testkit.TestDispatchers
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
public class SealedSourceTest {
    private val app: Context = RuntimeEnvironment.getApplication()
    private val folder = PracticeFolder(app)
    private val id = PracticeFolder.ID

    private fun TestScope.source(seal: TitleSeal) =
        AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false, seal)

    /** Everything a player can get out of a title. */
    private suspend fun everything(source: AssetPackSource): List<Any?> {
        val title = assertNotNull(source.title(id).getOrNull())
        val digests = assertNotNull(source.digests(id).getOrNull())
        val episodes = digests.map { (key, digest) -> assertNotNull(source.episode(key, digest).getOrNull()) }
        return listOf(title, digests, episodes, source.episodeDates(title.catalog, episodes.size))
    }

    private fun picture(source: AssetPackSource): ByteArray? =
        away { source.openAsset(id, PracticeFolder.CLIP).getOrNull()?.use { it.readBytes() } }

    /** Files are never opened on the thread that draws. */
    private fun <T> away(work: () -> T): T {
        val task = FutureTask(Callable(work))
        Thread(task).start()
        return task.get()
    }

    @Test
    public fun aSealedTitleGivesWhatThePlainOneGives(): Unit =
        runTest {
            val files = folder.plain(NEWER)
            folder.install(files)
            val plain = source(TitleSeal.of(app))
            val expected = everything(plain)
            assertContentEquals(PracticeFolder.PICTURE, picture(plain))
            val signed = folder.signed(files)
            for (other in listOf(folder.sealed(files), signed)) {
                folder.install(other)
                val source = source(folder.seal())
                assertEquals(expected, everything(source))
                assertContentEquals(PracticeFolder.PICTURE, picture(source))
                assertContentEquals(PracticeFolder.PICTURE, source.beside(id, PracticeFolder.NOTE))
                assertNull(source.beside(id, "nothing.json"))
                assertNull(source.lock(id))
                assertEquals(PracticeFolder.DOOR.takeIf { other !== signed }, source.door(id)?.number)
            }
        }

    /** His page bears the mark of his door. With another guest's mark it would be that guest's page. */
    @Test
    public fun amongManyGuestsHeHasHisOwnDoor(): Unit =
        runTest {
            folder.install(folder.sealed(folder.plain(NEWER), neighbour = true))
            val source = source(folder.seal(key = null))
            assertNotEquals(PracticeFolder.DOOR, assertNotNull(source.lock(id)).doors.first().number)
            assertTrue(source.admit(id, folder.invitation))
            assertEquals(PracticeFolder.DOOR, source.door(id)?.number)
        }

    @Test
    public fun aLockedTitleSaysSoAndGivesNothing(): Unit =
        runTest {
            folder.install(folder.sealed(folder.plain(NEWER)))
            for (key in listOf(null, folder.wrongKey)) {
                val source = source(folder.seal(key))
                assertIs<Outcome.Err>(source.title(id))
                assertIs<Outcome.Err>(source.episode(EpisodeKey(id, FIRST_SEASON, PracticeFolder.DOOR)))
                assertNull(picture(source))
                assertNull(source.beside(id, PracticeFolder.NOTE))
                assertNull(source.door(id))
                assertEquals(PracticeFolder.DOOR, assertNotNull(source.lock(id)).doors.single().number)
            }
        }

    @Test
    public fun aFolderNobodySignedNeverWinsOverTheOneInTheApp(): Unit =
        runTest {
            val newer = folder.plain(NEWER)
            val sealed = folder.sealed(newer)
            bundle(folder.sealed(folder.plain(OLDER)))
            val source = source(folder.seal())
            val swapped = sealed + ("title.pack" to newer.getValue("title.pack"))
            for ((files, winner) in listOf(newer to OLDER, sealed to NEWER, swapped to OLDER)) {
                folder.install(files)
                assertEquals(
                    winner,
                    source
                        .title(id)
                        .getOrNull()
                        ?.manifest
                        ?.version,
                )
            }
        }

    @Test
    public fun aBrokenSealIsNotALock(): Unit =
        runTest {
            val sealed = folder.sealed(folder.plain(NEWER))
            for (gone in listOf("seal.json", "seal.sig", "index.json")) {
                folder.install(sealed - gone)
                val source = source(folder.seal(null))
                assertIs<Outcome.Err>(source.title(id))
                assertNull(source.lock(id), gone)
            }
        }

    /** Nothing here hands the seal its keys: it finds them in the app, or it does not. */
    @Test
    public fun whomTheAppTrustsStandsInTheAppItself(): Unit =
        runTest {
            val plain = folder.plain(NEWER)
            val sealed = folder.sealed(plain)
            folder.install(plain)
            assertNotNull(source(TitleSeal.of(app)).title(id).getOrNull(), "without a list a plain folder is read")
            lay("trusted.apk", mapOf(LIST to folder.list.encodeToByteArray()))
            assertIs<Outcome.Err>(source(TitleSeal.of(app)).title(id))
            folder.install(sealed)
            val source = source(TitleSeal.of(app))
            assertIs<Outcome.Err>(source.title(id))
            assertTrue(source.admit(id, folder.invitation))
            assertNotNull(source.title(id).getOrNull())
            lay("damaged.apk", mapOf(LIST to folder.list.drop(PIECE_OF_A_LINE).encodeToByteArray()))
            for (files in listOf(plain, sealed)) {
                folder.install(files)
                val nobody = source(TitleSeal.of(app))
                assertIs<Outcome.Err>(nobody.title(id), "a damaged list lets nobody in")
                assertNull(nobody.lock(id))
            }
        }

    /** What the app itself brings along. */
    private fun bundle(files: Map<String, ByteArray>) =
        lay("bundled.apk", files.mapKeys { (path, _) -> "titles/mini/$path" })

    /** An archive laid over the assets of the test. The last one wins. */
    private fun lay(
        name: String,
        files: Map<String, ByteArray>,
    ) {
        val apk = File(app.cacheDir, name)
        ZipOutputStream(apk.outputStream()).use { zip ->
            for ((path, bytes) in files) {
                zip.putNextEntry(ZipEntry("assets/$path"))
                zip.write(bytes)
            }
        }
        AssetManager::class.java.getMethod("addAssetPath", String::class.java).invoke(app.assets, apk.path)
    }

    @Test
    public fun aSealedFilmBeginsInItsMiddleAndABrokenPieceIsNeverItsEnd(): Unit =
        runTest {
            val sealed = folder.sealed(folder.plain(NEWER))
            val path = folder.place("assets/${Hash.sha256(PracticeFolder.FILM).hex}")
            val middle = PracticeFolder.FILM.size / HALVES
            val broken = sealed.getValue(path).copyOf().also { it[middle] = it[middle].inc() }
            for ((files, whole) in listOf(sealed to true, sealed + (path to broken) to false)) {
                folder.install(files)
                val source = source(folder.seal())
                val late = middle + PIECE
                val end =
                    away {
                        film(source).use {
                            it.skip(late.toLong())
                            it.readBytes()
                        }
                    }
                assertContentEquals(PracticeFolder.FILM.copyOfRange(late, PracticeFolder.FILM.size), end)
                val all = away { film(source).use { runCatching { it.readBytes() } } }
                assertEquals(whole, all.isSuccess)
                assertEquals(whole, all.exceptionOrNull() !is BrokenSeal)
            }
        }

    /** The folder of a download may change under a running app. Whoever shows a picture must not find out in its middle. */
    @Test
    public fun aPictureExchangedInItsFolderIsNoLongerGivenOut(): Unit =
        runTest {
            val files = folder.sealed(folder.plain(NEWER))
            folder.install(files)
            val source = source(folder.seal())
            assertContentEquals(PracticeFolder.PICTURE, picture(source))
            val place = folder.place("assets/${Hash.sha256(PracticeFolder.PICTURE).hex}")
            val file = File(app.filesDir, "titles/${id.value}/$place")
            file.writeBytes(files.getValue(place).copyOf().also { it[it.lastIndex] = it.last().inc() })
            assertTrue(file.setLastModified(LATER))
            assertNull(picture(source))
        }

    private fun film(source: AssetPackSource) = assertNotNull(source.openAsset(id, PracticeFolder.FILM_ID).getOrNull())

    private companion object {
        val FIRST_SEASON = studio.kernel.SeasonId("s1")
        const val OLDER = 2
        const val NEWER = 3
        const val HALVES = 2
        const val LATER = 4_102_444_800_000
        const val PIECE = 64 * 1024
        const val LIST = "seal/keys.txt"
        const val PIECE_OF_A_LINE = 20
    }
}
