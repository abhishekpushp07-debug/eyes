package studio.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.DialogAction
import studio.ui.kit.components.Overlay
import studio.ui.kit.components.OverlayLayer
import studio.ui.kit.components.SystemDialog
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SheetsShotsTest {
    @Test
    fun sheetAndDialogPositions() {
        val sheet =
            BottomSheet("Share with") {
                Text("Messages")
                Text("Nearby devices")
                Text("Save to files")
            }
        render("sheet-open", sheet)
        render("sheet-drag", sheet, HALF)
        render(
            "dialog-required",
            SystemDialog(
                "Low storage",
                "Free up space to continue.",
                DialogAction("OK") {
                },
                required = true,
            ),
        )
        render(
            "dialog-confirm",
            SystemDialog(
                "Remove file?",
                "This action is permanent.",
                DialogAction("Remove") {
                },
                DialogAction("Cancel") {},
            ),
        )
    }

    private fun render(
        name: String,
        overlay: Overlay,
        progress: Float = OPEN,
    ) {
        Shot.capture(name, ShotConfig(WIDTH, HEIGHT, dark = true)) {
            StudioTheme {
                Box(Modifier.fillMaxSize().background(Studio.colors.surface1)) {
                    OverlayLayer(overlay, { progress }, Modifier) {}
                }
            }
        }
    }

    private companion object {
        const val OPEN = 0f
        const val HALF = 0.5f
        const val WIDTH = 360
        const val HEIGHT = 300
    }
}
