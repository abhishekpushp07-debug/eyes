package studio.media.bench

import android.content.ContextWrapper
import android.os.Looper
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The real threads on the track of the desktop, which hears nothing. The file never opens, so no codec is asked. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class BenchThreadsTest {
    private val cache = Files.createTempDirectory("bench").toFile()
    private val sources = List(2) { LayerSource(AssetId("layers-$it"), 1_000, listOf(0, 1)) }
    private val asleep = CountDownLatch(1)
    private var fails = 0
    private val resting =
        object : TapeWork {
            override fun fill(out: ByteBuffer) = TapeStep.REST

            override fun after(step: TapeStep) = asleep.countDown()
        }

    @AfterTest
    fun over() {
        cache.deleteRecursively()
    }

    private fun running() = Thread.getAllStackTraces().keys.filter { it.name.startsWith("bench-") && it.isAlive }

    private fun ends() {
        running().forEach { it.join(5_000) }
        assertEquals(emptyList(), running().map { it.name })
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** An empty piece can only be appended while the file is there. */
    private fun LayerSource.touch() = pcm.append(ByteBuffer.allocateDirect(0))

    private fun givenBack() {
        for (source in sources) assertFailsWith<IOException> { source.touch() }
        assertEquals(emptyList(), cache.list().orEmpty().toList())
    }

    /** It fails while the other thread already sleeps: that one has to be woken. */
    @Test
    fun aFileThatDoesNotOpenIsToldAndNothingStaysBehind() {
        val asked = mutableListOf<AssetId>()
        val threads =
            BenchThreads(
                { cache },
                { file ->
                    sources.single { it.file == file }.touch()
                    synchronized(asked) { asked += file }
                    asleep.await(5, TimeUnit.SECONDS)
                    null
                },
                sources,
            )
        threads.start(resting) { fails++ }
        ends()
        assertEquals(sources.map { it.file }.toSet(), asked.toSet(), "each had its room before it was read")
        assertTrue(fails > 0)
        givenBack()
    }

    @Test
    fun whoeverLeavesInTheMiddleGetsEverythingBack() {
        val left = CountDownLatch(1)
        val threads =
            BenchThreads(
                { cache },
                {
                    left.await(5, TimeUnit.SECONDS)
                    null
                },
                sources,
            )
        threads.start(resting) { fails++ }
        assertTrue(asleep.await(5, TimeUnit.SECONDS))
        threads.close()
        left.countDown()
        ends()
        givenBack()
    }

    /** He presses Play in the very moment in which the thread lies down. A press that is lost is a key that does nothing. */
    @Test
    fun anOrderThatComesWhileItLiesDownIsNotSleptThrough() {
        val threads = BenchThreads({ cache }, { null }, emptyList())
        val again = CountDownLatch(2)
        val work =
            object : TapeWork {
                override fun fill(out: ByteBuffer) = TapeStep.REST.also { again.countDown() }

                override fun after(step: TapeStep) {
                    if (again.count > 0) threads.wake()
                }
            }
        threads.start(work) { fails++ }
        assertTrue(again.await(5, TimeUnit.SECONDS), "it looks once more before it sleeps")
        threads.close()
        ends()
        assertEquals(0, fails)
    }

    /** Without a recording nobody else can wake it. */
    @Test
    fun closingWakesTheOneThatSleeps() {
        val threads = BenchThreads({ cache }, { null }, emptyList())
        threads.start(resting) { fails++ }
        assertTrue(asleep.await(5, TimeUnit.SECONDS))
        threads.close()
        ends()
        assertEquals(0, fails)
    }

    /** Android looks at the disk, and may write, as soon as it is asked for this folder. A page must not wait for that. */
    @Test
    fun aPageOpensWithoutAskingForAFolder() {
        var onMain = 0
        val away = CountDownLatch(1)
        val phone =
            object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                override fun getApplicationContext() = this

                override fun getCacheDir(): File {
                    if (Looper.myLooper() == Looper.getMainLooper()) onMain++ else away.countDown()
                    return cache
                }
            }
        val sound = BenchSound(AssetId("layers"), 1_000, List(5) { BenchSide.MIDDLE })
        benchPlayer(phone, { null }) { _, _ -> null }.run {
            open(sound)
            assertTrue(away.await(5, TimeUnit.SECONDS), "asked by the one that decodes")
            close()
        }
        benchPair(phone, { null }) { _, _ -> null }.run {
            open(sound, 0L, sound, 0L)
            close()
        }
        ends()
        assertEquals(0, onMain, "on the thread that draws")
    }
}
