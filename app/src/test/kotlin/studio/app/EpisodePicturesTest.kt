package studio.app

import android.app.Application
import android.graphics.Color
import android.view.View
import androidx.activity.ComponentActivity
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.kernel.Hash
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class EpisodePicturesTest {
    @get:Rule val files = TemporaryFolder()

    private val stages = listOf("lock", "conversation", "proof", "tool", "day", "ending")
    private val report = StringBuilder()
    private val manifest get() = files.root.resolve("complete.txt")

    private fun frame(stage: String) = files.root.resolve("$stage-w${WIDTH}dp-h${HEIGHT}dp-night-1.0.png")

    private fun capture(): EpisodePictures {
        val pictures = EpisodePictures(files.root, report)
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val root = View(owner.get())
            owner.get().setContentView(root)
            root.layout(ORIGIN, ORIGIN, WIDTH, HEIGHT)
            for (stage in stages) {
                root.setBackgroundColor(if (stage == "ending") Color.BLUE else Color.RED)
                pictures.observe(stage, root, dark = true)
            }
        }
        return pictures
    }

    @Test
    fun completionListsOnlyTheSixFramesAndReportsTheirWrittenBytes() {
        val pictures = capture()
        assertFalse(manifest.exists())
        pictures.finish()
        assertEquals(stages.map { frame(it).name }, manifest.readLines())
        val expected =
            buildString {
                for (stage in stages) {
                    val file = frame(stage)
                    appendLine("episodePicture=${file.name} sha256=${Hash.sha256(file.readBytes()).hex}")
                }
                System.getProperty("studio.captureRevision")?.let { appendLine("episodePictureRevision=$it") }
            }
        assertEquals(expected, report.toString())
    }

    @Test
    fun replacingTheLastFrameWithAnotherValidCaptureRefusesTheWholeRun() {
        manifest.writeText("stale")
        val pictures = capture()
        val replacement = frame("lock").readBytes()
        val last = frame("ending")
        assertFalse(last.readBytes().contentEquals(replacement))
        last.writeBytes(replacement)
        assertFailsWith<IllegalStateException> { pictures.finish() }
        assertFalse(manifest.exists())
        assertTrue(report.isEmpty())
    }

    private companion object {
        const val ORIGIN = 0
        const val WIDTH = 32
        const val HEIGHT = 48
    }
}
