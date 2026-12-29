package look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import java.io.File

private val out = File(System.getProperty("look.out")).apply { mkdirs() }

enum class Tongue(val tag: String) { HINGLISH("hi-Latn"), HINDI("hi"), ENGLISH("en") }

data class Phone(
    val dark: Boolean = true,
    val font: Float = 1f,
    val width: Int = 360,
    val height: Int = 720,
    val tongue: Tongue = Tongue.HINGLISH,
    val still: Boolean = false,
)

@Composable
fun Dressed(phone: Phone, content: @Composable () -> Unit) {
    StudioTheme(dark = phone.dark, reduceMotion = phone.still) {
        CompositionLocalProvider(LocalStudioLexicon provides Words.of(phone.tongue.tag)) {
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { content() }
        }
    }
}

/** One picture of a screen after [atMs] of its own time. */
fun picture(phone: Phone, scale: Float = 1f, atMs: Long = 400, content: @Composable () -> Unit): Image {
    val scene =
        ImageComposeScene((phone.width * scale).toInt(), (phone.height * scale).toInt(), Density(scale, phone.font)) { Dressed(phone, content) }
    try {
        var image = scene.render(0)
        for (at in 16..atMs step 16) image = scene.render(at * 1_000_000)
        return image
    } finally {
        scene.close()
    }
}

/** Many screens on one sheet, because one sheet is looked at faster than twelve pictures. */
fun sheet(name: String, pictures: List<Image>, across: Int = 4) {
    val gap = 12
    val rows = pictures.chunked(across)
    val surface = Surface.makeRasterN32Premul(rows.maxOf { row -> row.sumOf { it.width + gap } }, rows.sumOf { row -> row.maxOf { it.height } + gap })
    surface.canvas.clear(0xFF7F7F7F.toInt())
    var top = 0f
    for (row in rows) {
        var left = 0f
        for (image in row) {
            surface.canvas.drawImage(image, left, top)
            left += image.width + gap
        }
        top += row.maxOf { it.height } + gap
    }
    File(out, "$name.png").writeBytes(requireNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)).bytes)
}

/** Let screen time pass, and what a timer changed reach the screen before and after it. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.pass(ms: Long) {
    waitForIdle()
    mainClock.advanceTimeBy(ms)
    waitForIdle()
    mainClock.advanceTimeBy(200)
    waitForIdle()
}
