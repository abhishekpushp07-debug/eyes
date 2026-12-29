package studio.platform.device

/** Read the platform's current status, or null when unavailable. Moderate and worse are throttled. */
public fun interface ThermalSignal {
    public enum class Level { NORMAL, LIGHT, THROTTLED }

    public fun current(): Level?
}
