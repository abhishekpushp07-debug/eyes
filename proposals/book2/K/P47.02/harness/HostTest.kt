import android.app.ActivityManager
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.platform.device.DeviceTier
import studio.platform.device.deviceTier
import studio.platform.device.deviceTierName
import studio.platform.device.effectsTier
import studio.platform.device.settingName
import studio.platform.memory.MemoryBudget

class HostTest {
    @Test fun aSingleReadKeepsDistinctCostsBehindTheSameLabel() {
        for ((bytes, expected) in listOf(3_000_000_000L to DeviceTier.Lite, 3_000_000_001L to DeviceTier.Floor)) {
            val manager = ActivityManager(bytes)
            val base = deviceTier(manager, 60f)
            val budget = MemoryBudget(base)
            assertEquals(expected, base)
            assertEquals("LOW", base.settingName())
            repeat(3) {
                assertEquals(DeviceTier.Lite, base.effectsTier(true))
                assertEquals(expected, base.effectsTier(false))
            }
            val mib = if (expected == DeviceTier.Lite) 48L else 96L
            assertEquals(mib * 1024 * 1024, budget.softBytes)
            assertEquals(1, manager.reads)
            assertEquals(base.settingName(), deviceTierName(manager, 60f))
        }
    }

    @Test fun lowRamSignalWinsEvenOnALargeDevice() {
        assertEquals(DeviceTier.Lite, deviceTier(ActivityManager(12_000_000_000L, true), 120f))
    }
}
