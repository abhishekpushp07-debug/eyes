package studio.platform.device

import android.app.ActivityManager
import android.os.Build

public enum class DeviceTier {
    Lite,
    Floor,
    Mid,
    Reference,
    ;

    // Old direct field references can still resolve. These are not extra enum entries.
    public companion object {
        @JvmField public val FLOOR: DeviceTier = Floor
        @JvmField public val MID: DeviceTier = Mid
        @JvmField public val REFERENCE: DeviceTier = Reference
    }
}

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
        val memory = device.memory
        if (memory.lowRam || memory.ramBytes <= LITE_BYTES) return DeviceTier.Lite
        val constrained = memory.heapMb < MIN_HEAP_MB || device.cores < MIN_CORES || device.api < MIN_API
        if (memory.ramBytes <= FLOOR_BYTES || constrained) return DeviceTier.Floor
        val capable = memory.ramBytes >= REFERENCE_BYTES && device.performanceClass >= ANDROID_13
        val fast = device.refreshHz >= FAST_HZ && device.cores >= FAST_CORES
        return if (capable && fast) DeviceTier.Reference else DeviceTier.Mid
    }

    private const val UNKNOWN = 0
    private const val MIN_API = 26
    private const val ANDROID_13 = 33
    private const val LITE_BYTES = 3_000_000_000L
    private const val FLOOR_BYTES = 4_000_000_000L
    private const val REFERENCE_BYTES = 8_000_000_000L
    private const val MIN_HEAP_MB = 192
    private const val MIN_CORES = 4
    private const val FAST_CORES = 8
    private const val FAST_HZ = 90f
}

/** Always derive from the saved base tier, even on repeated saver events. */
public fun DeviceTier.effectsTier(batterySaver: Boolean): DeviceTier {
    if (!batterySaver) return this
    return when (this) {
        DeviceTier.Lite -> DeviceTier.Lite
        DeviceTier.Floor -> DeviceTier.Lite
        DeviceTier.Mid -> DeviceTier.Floor
        DeviceTier.Reference -> DeviceTier.Mid
    }
}

public fun DeviceTier.settingName(): String =
    when (this) {
        DeviceTier.Lite -> "LOW"
        DeviceTier.Floor -> "LOW"
        DeviceTier.Mid -> "STANDARD"
        DeviceTier.Reference -> "HIGH"
    }

/** Sample once per startup. A debug host may select a different base before deriving effects. */
public fun deviceTier(
    manager: ActivityManager,
    refreshHz: Float,
): DeviceTier = DeviceTierProbe.probe(manager, refreshHz)

/** Stable labels at the platform boundary. Retain the typed base for effects. */
public fun deviceTierName(
    manager: ActivityManager,
    refreshHz: Float,
): String = deviceTier(manager, refreshHz).settingName()
