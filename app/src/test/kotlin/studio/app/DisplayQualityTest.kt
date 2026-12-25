package studio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.platform.Quality
import studio.testkit.TestDispatchers
import studio.ui.kit.effects.DeviceTier
import studio.ui.settings.HubQuality
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.platform.device.DeviceTier as HardwareTier

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class DisplayQualityTest {
    @Test
    fun automaticUsesHardwareAndRecoveryAlwaysWins() {
        val normal = RenderPolicy(false)
        assertEquals(DeviceTier.STANDARD, Quality.AUTO.renderTier(HardwareTier.MID, normal))
        assertEquals(DeviceTier.HIGH, Quality.AUTO.renderTier(HardwareTier.REFERENCE, normal))
        assertEquals(DeviceTier.LOW, Quality.AUTO.renderTier(HardwareTier.FLOOR, normal))
        assertEquals(DeviceTier.LOW, Quality.LOW.renderTier(HardwareTier.REFERENCE, normal))
        assertEquals(DeviceTier.HIGH, Quality.HIGH.renderTier(HardwareTier.FLOOR, normal))
        assertEquals(DeviceTier.LOW, Quality.HIGH.renderTier(HardwareTier.REFERENCE, RenderPolicy(true)))
    }

    @Test
    fun theLatestChangeReachesTheRendererEvenAfterClosingSettings() =
        runTest {
            val graph = TestGraph(TestDispatchers(testScheduler), TestPacks()).graph
            val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
            val host = RootHost(graph, scope, null, MINI_ID)
            try {
                host.start(null)
                testScheduler.advanceUntilIdle()
                host.settingsVisible.value = true
                val editor = host.editor
                editor.change(editor.local.copy(quality = HubQuality.LOW))
                editor.change(editor.local.copy(quality = HubQuality.HIGH, autoSend = true))
                host.settingsVisible.value = false
                testScheduler.advanceUntilIdle()
                assertTrue(graph.settings.state.value.autoSend)
                assertEquals(Quality.HIGH, graph.settings.state.value.quality)
                assertEquals(DeviceTier.HIGH, host.preferences.value.tier)
            } finally {
                host.destroy()
                scope.coroutineContext.job.join()
            }
        }
}
