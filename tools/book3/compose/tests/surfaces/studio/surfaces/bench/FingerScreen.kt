package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventType
import java.io.File
import javax.imageio.ImageIO
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Desk
import studio.ui.testkit.ShotConfig

/** The calls of the Android helper of the same name, on a [Desk]. */
internal fun fingerScreen(content: @Composable () -> Unit, play: FingerScreen.() -> Unit) {
    Desk(ShotConfig.PhoneSmall, density = 1f).use { desk ->
        desk.show { benchWords { StudioTheme(dark = true, content = content) } }
        FingerScreen(desk).apply { pause(FRAME) }.play()
    }
}

internal class FingerScreen(private val desk: Desk) {
    fun down(x: Float, y: Float) = touch(PointerEventType.Press, x, y)

    fun to(x: Float, y: Float) = touch(PointerEventType.Move, x, y)

    fun up(x: Float, y: Float) = touch(PointerEventType.Release, x, y)

    fun pause(ms: Long) = desk.advance(ms)

    fun light(x: Float, y: Float): Float {
        val glass = ImageIO.read(desk.save(File.createTempFile("glass", ".png")))
        return Color(glass.getRGB(x.toInt(), y.toInt())).luminance()
    }

    private fun touch(type: PointerEventType, x: Float, y: Float) {
        desk.touch(type, x, y)
        desk.advance(FRAME)
    }
}

/** The desk has one clock for each picture anyway. */
internal fun onOwnClock(play: () -> Unit) = play()

/** The desk has no volume keys: it is never mute. */
internal fun loudPhone() = Unit

private const val FRAME = 16L
