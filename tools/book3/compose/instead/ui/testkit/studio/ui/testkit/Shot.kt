package studio.ui.testkit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import java.io.File

/** The same calls as on Android. The pictures go to `studio.look.out` and are compared with nothing. */
public object Shot {
    public fun capturePressed(name: String, config: ShotConfig, content: @Composable (MutableInteractionSource) -> Unit) {
        val source = MutableInteractionSource()
        captureFile(name, config, press = source) { content(source) }
    }

    public fun capture(name: String, config: ShotConfig = ShotConfig.PhoneTall, content: @Composable () -> Unit) {
        captureFile(name, config, content = content)
    }

    internal fun captureFile(
        name: String,
        config: ShotConfig,
        audit: Boolean = false,
        press: MutableInteractionSource? = null,
        content: @Composable () -> Unit,
    ): File =
        Desk(config).use { desk ->
            desk.show(content)
            desk.advance(SETTLE)
            if (press != null) check(press.tryEmit(PressInteraction.Press(Offset.Zero)))
            desk.advance(SETTLE)
            if (audit) desk.checkMatrixLayout()
            val night = if (config.dark) "night" else "notnight"
            desk.save(File(System.getProperty("studio.look.out"), "$name-w${config.widthDp}dp-h${config.heightDp}dp-$night-${config.fontScale}.png"))
        }

    private const val SETTLE = 16L
}
