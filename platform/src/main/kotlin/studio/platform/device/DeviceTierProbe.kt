package studio.platform.device

import android.app.ActivityManager
import android.os.Build

internal enum class DeviceTier { FLOOR, MID, REFERENCE }

internal data class DeviceMemory(
    val lowRam: Boolean,
    val heapMb: Int,
    val ramBytes: Long,
)

internal data class DeviceDescription(
    val api: Int,
    val memory: DeviceMemory,
    val performanceClass: Int,
    val cores: Int,
    val refreshHz: Float,
)

internal object DeviceTierProbe {
    fun probe(
        manager: ActivityManager,
        refreshHz: Float,
        forced: DeviceTier? = null,
    ): DeviceTier {
        if (forced != null) return forced
        val ram = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        val memory = DeviceMemory(manager.isLowRamDevice, manager.memoryClass, ram.totalMem)
        val api = Build.VERSION.SDK_INT
        val performance = if (api >= Build.VERSION_CODES.S) Build.VERSION.MEDIA_PERFORMANCE_CLASS else UNKNOWN
        val cores = Runtime.getRuntime().availableProcessors()
        return classify(DeviceDescription(api, memory, performance, cores, refreshHz))
    }

    fun classify(
        device: DeviceDescription,
        forced: DeviceTier? = null,
    ): DeviceTier {
        if (forced != null) return forced
        if (constrained(device)) return DeviceTier.FLOOR
        val capable = device.memory.ramBytes >= REFERENCE_BYTES && device.performanceClass >= ANDROID_13
        val fast = device.refreshHz >= FAST_HZ && device.cores >= FAST_CORES
        return if (capable && fast) DeviceTier.REFERENCE else DeviceTier.MID
    }

    private fun constrained(device: DeviceDescription): Boolean {
        val memory = device.memory
        val tight = memory.lowRam || memory.ramBytes < FLOOR_BYTES || memory.heapMb < MIN_HEAP_MB
        return tight || device.cores < MIN_CORES || device.api < MIN_API
    }

    private const val UNKNOWN = 0
    private const val MIN_API = 26
    private const val ANDROID_13 = 33
    private const val FLOOR_BYTES = 4_000_000_000L
    private const val REFERENCE_BYTES = 8_000_000_000L
    private const val MIN_HEAP_MB = 192
    private const val MIN_CORES = 4
    private const val FAST_CORES = 8
    private const val FAST_HZ = 90f
}

/** Stable labels at the platform boundary. Call once and cache the result per process. */
public fun deviceTierName(
    manager: ActivityManager,
    refreshHz: Float,
): String =
    when (DeviceTierProbe.probe(manager, refreshHz)) {
        DeviceTier.FLOOR -> "LOW"
        DeviceTier.MID -> "STANDARD"
        DeviceTier.REFERENCE -> "HIGH"
    }
