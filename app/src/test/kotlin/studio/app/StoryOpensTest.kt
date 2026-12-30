package studio.app

import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** The other journeys do their work with the disk on the first thread too, one step after the other. Here it has its own. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StoryOpensTest.App::class, qualifiers = "w412dp-h915dp-mdpi")
internal class StoryOpensTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun aStoryOpensWithoutTheDiskOnTheFirstThread() {
        val app = RuntimeEnvironment.getApplication() as App
        StrictJourney().use {
            SlicePlayer(frames).use { player ->
                player.boot()
                player.advanceUntil("sounds") { app.asked.get() > NOBODY }
                player.settle()
            }
        }
    }

    /** The folder is the one that Android makes when it is asked for, as on a phone. */
    internal class App : FrameApp() {
        val asked = AtomicInteger()

        override fun createGraph(): AppGraph {
            val ports = TestGraph(tasks.dispatchers.copy(io = Dispatchers.IO), source())
            return AppGraph(
                object : GraphPorts by ports {
                    override fun sounds(): File = cacheDir.also { asked.incrementAndGet() }
                },
            )
        }
    }

    private companion object {
        const val NOBODY = 0
    }
}
