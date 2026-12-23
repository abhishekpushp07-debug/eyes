package studio.kernel

/** Wall time may jump. Use only the monotonic counter to measure elapsed time. */
public interface WallClock {
    public fun monotonicMs(): Long

    public fun epochMs(): Long
}
