package studio.ui.phone

import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PlaceId
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.shellLayers
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals

// Exercise the two outer window classes and a return to compact dimensions.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ShellLargeScreenShotsTest {
    @Test
    fun overlaySurvivesWindowChangesAndRestoresTheScene() {
        val scene = PhoneUiState<String>(locked = false, scene = PlaceId("outside"))
        val state = mutableStateOf(scene.copy(overlay = fixtureQuestion))
        val slots = sampleSlots {}
        val sizes = listOf(ShotConfig.FoldOpen, ShotConfig(1280, 800), ShotConfig.PhoneSmall)
        withShell({ shellLayers(state::value, slots) {} }) { view ->
            for (size in sizes) {
                view.resizeShell(size.widthDp, size.heightDp)
                assertEquals(listOf("Choose"), view.shellText())
            }
            state.value = scene
            view.settleShell()
            assertEquals(listOf("outside"), view.shellText())
        }
    }
}
