package studio.platform

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import studio.platform.device.DeviceDescription
import studio.platform.device.DeviceMemory
import studio.platform.device.DeviceTier
import studio.platform.device.DeviceTier.Floor
import studio.platform.device.DeviceTier.Lite
import studio.platform.device.DeviceTier.Mid
import studio.platform.device.DeviceTier.Reference
import studio.platform.device.DeviceTierProbe
import studio.platform.device.effectsTier
import studio.platform.device.settingName

class DeviceTierLiteTest {
    private fun fake(
        bytes: Long = 8_000_000_000L,
        lowRam: Boolean = false,
        heap: Int = 192,
        api: Int = 33,
        performance: Int = 33,
        cores: Int = 8,
        hz: Float = 90f,
    ) = DeviceDescription(api, DeviceMemory(lowRam, heap, bytes), performance, cores, hz)

    @Test fun sixteenDeviceDescriptions() {
        val cases = listOf(
            fake(2_000_000_000L, heap = 128) to Lite,
            fake(3_000_000_000L) to Lite,
            fake(lowRam = true) to Lite,
            fake(3_000_000_001L) to Floor,
            fake(4_000_000_000L) to Floor,
            fake(4_000_000_001L, api = 26, performance = 0, cores = 4) to Mid,
            fake(heap = 191) to Floor,
            fake(cores = 3) to Floor,
            fake(api = 25, performance = 0) to Floor,
            fake(performance = 0) to Mid,
            fake(7_999_999_999L) to Mid,
            fake(hz = 89f) to Mid,
            fake(cores = 7) to Mid,
            fake(performance = 32) to Mid,
            fake() to Reference,
            fake(12_000_000_000L, api = 35, performance = 35, hz = 120f) to Reference,
        )
        assertEquals(16, cases.size)
        for ((device, expected) in cases) {
            assertEquals(device.toString(), expected, DeviceTierProbe.classify(device))
        }
    }

    @Test fun debugOverrideCanForceEveryBaseAndBeCleared() {
        val device = fake(lowRam = true)
        assertEquals(listOf(Lite, Floor, Mid, Reference), DeviceTier.entries)
        for (forced in DeviceTier.entries) {
            assertEquals(forced, DeviceTierProbe.classify(device, forced))
            assertEquals(forced, DeviceTierProbe.classify(fake(), forced))
        }
        assertEquals(Lite, DeviceTierProbe.classify(device, forced = null))
    }

    @Test fun saverLowersEffectsOnceAndRestoresTheBase() {
        val device = fake()
        for ((base, reduced) in listOf(Lite to Lite, Floor to Lite, Mid to Floor, Reference to Mid)) {
            val saved = DeviceTierProbe.classify(device, forced = base)
            assertEquals(base, saved.effectsTier(false))
            repeat(2) { assertEquals(reduced, saved.effectsTier(true)) }
            assertEquals(base, saved.effectsTier(false))
        }
    }

    @Test fun existingFieldReferencesAndSettingLabels() {
        assertEquals(Floor, DeviceTier.FLOOR)
        assertEquals(Mid, DeviceTier.MID)
        assertEquals(Reference, DeviceTier.REFERENCE)
        assertEquals(listOf("LOW", "LOW", "STANDARD", "HIGH"), DeviceTier.entries.map { it.settingName() })
    }

    @Test fun prototypeSourceHasNoCatchAllBranches() {
        val path = "src/main/kotlin/studio/platform/device/DeviceTierProbe.kt"
        val source = listOf(File(path), File("platform", path)).first { it.isFile }.readText()
        // Conservative rule for this one file, independent of the switch subject.
        val code = source.replace(Regex("""(?s)/\*.*?\*/|//[^\n]*"""), " ")
        assertFalse(Regex("""\belse\s*->""").containsMatchIn(code))
    }
}
