package studio.testkit

import studio.kernel.WallClock

/** Advancing elapsed time moves both readings. Correcting calendar time never changes pacing. */
public class FakeWallClock(
    private var elapsedMs: Long = ZERO,
    private var calendarMs: Long = ZERO,
) : WallClock {
    override fun monotonicMs(): Long = elapsedMs

    override fun epochMs(): Long = calendarMs

    public fun advanceBy(milliseconds: Long) {
        require(milliseconds >= ZERO) { "Elapsed time cannot move backwards" }
        val elapsed = Math.addExact(elapsedMs, milliseconds)
        val calendar = Math.addExact(calendarMs, milliseconds)
        elapsedMs = elapsed
        calendarMs = calendar
    }

    public fun setEpochMs(value: Long) {
        calendarMs = value
    }

    private companion object {
        const val ZERO = 0L
    }
}
