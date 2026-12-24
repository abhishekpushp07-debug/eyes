package studio.ui.phone

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.ui.phone.shell.Indicator
import studio.ui.phone.shell.indicators
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class IndicatorsTest {
    @Test
    fun theShellSeesOnlyResolvedBooleans() {
        val active = mutableStateOf(false)
        val always = Indicator(AssetId("signal"), "Signal")
        val optional = Indicator(AssetId("link"), "Connected", active)
        val visible = mutableSetOf<AssetId>()
        withShell({
            indicators(persistentListOf(always, optional)) { id ->
                DisposableEffect(id) {
                    visible.add(id)
                    onDispose { visible.remove(id) }
                }
            }
        }) { view ->
            assertEquals(setOf(always.icon), visible)
            active.value = true
            view.settleShell()
            assertEquals(setOf(always.icon, optional.icon), visible)
            active.value = false
            view.settleShell()
            assertEquals(setOf(always.icon), visible)
        }
    }
}
