package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Ten synthetic live states in each tall palette plus four large-type small-screen states.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ChatLiveShotsTest {
    private val output = File("build/reports/chat/live")

    @Test
    fun renderTheLiveStateMatrixWithoutUpdatingApprovedBaselines() {
        output.mkdirs()
        val tall = ChatViewport(412, 915)
        val small = ChatViewport(scale = 1.3f)
        val frames = render(tall, false) + render(tall, true) + render(small, false)
        assertEquals(24, frames.distinct().size)
        assertTrue(frames.all { it.length() > 0 })
        Logger.getLogger("ChatLive").info("synthetic_png_bytes=${frames.sumOf { it.length() }}")
    }

    private fun render(
        viewport: ChatViewport,
        dark: Boolean,
    ): List<File> {
        val files = mutableListOf<File>()
        val active = mutableStateOf(LiveScene.COMPOSING)
        val screens = LiveScenes(dark, viewport.width)
        val matrix = if (viewport.scale > 1f) LiveScene.entries.take(4) else LiveScene.entries
        val palette = if (dark) "night" else "day"
        withConversation(viewport, content = {
            key(active.value) { screens.show(active.value) }
        }) { view ->
            for (scene in matrix) {
                active.value = scene
                view.layoutChat()
                val image = view.captureChat()
                assertEquals(viewport.height, image.height)
                assertEquals(viewport.width, image.width)
                val file = File(output, "${viewport.width}-$palette-${scene.name}.png")
                file.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                files.add(file)
                image.recycle()
            }
        }
        return files
    }
}
