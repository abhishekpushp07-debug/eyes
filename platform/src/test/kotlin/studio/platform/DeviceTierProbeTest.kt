package studio.platform

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.platform.device.DeviceDescription
import studio.platform.device.DeviceMemory
import studio.platform.device.DeviceTier
import studio.platform.device.DeviceTierProbe

internal class DeviceTierProbeTest {
    @Test
    fun classificationAndDebugOverride() {
        val ram = DeviceMemory(false, HEAP, LARGE)
        val fast = DeviceDescription(API, ram, CLASS, CORES, RATE)
        val cases =
            listOf(
                fast to DeviceTier.REFERENCE,
                fast.copy(refreshHz = THRESHOLD) to DeviceTier.REFERENCE,
                fast.copy(memory = ram.copy(lowRam = true)) to DeviceTier.FLOOR,
                fast.copy(memory = ram.copy(ramBytes = SMALL.dec())) to DeviceTier.FLOOR,
                fast.copy(memory = ram.copy(heapMb = LOW)) to DeviceTier.FLOOR,
                fast.copy(cores = FEW) to DeviceTier.FLOOR,
                fast.copy(api = OLD) to DeviceTier.FLOOR,
                fast.copy(memory = ram.copy(ramBytes = SMALL)) to DeviceTier.MID,
                fast.copy(memory = ram.copy(ramBytes = LARGE.dec())) to DeviceTier.MID,
                fast.copy(performanceClass = UNKNOWN) to DeviceTier.MID,
                fast.copy(cores = CORES.dec()) to DeviceTier.MID,
                fast.copy(refreshHz = STANDARD) to DeviceTier.MID,
            )
        for ((device, expected) in cases) {
            assertEquals(expected, DeviceTierProbe.classify(device))
            assertEquals(DeviceTier.FLOOR, DeviceTierProbe.classify(device, DeviceTier.FLOOR))
        }
    }

    private companion object {
        const val HEAP = 256
        const val LARGE = 8_000_000_000L
        const val SMALL = 4_000_000_000L
        const val API = 35
        const val OLD = 25
        const val CLASS = 33
        const val CORES = 8
        const val RATE = 120f
        const val THRESHOLD = 90f
        const val LOW = 128
        const val FEW = 2
        const val UNKNOWN = 0
        const val STANDARD = 60f
    }
}
