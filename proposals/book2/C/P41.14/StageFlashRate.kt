package studio.script.compiler.check

/** One possible excursion on a reachable timeline. Percentages are upper bounds, rounded up. */
internal data class StageSwing(val atMs: Long, val screenPercent: Int, val changePercent: Int)

internal fun stageFlashRate(swings: Iterable<StageSwing>): String? = StageFlashWindow().append(swings)

/** One compiler path. Keep this window across segment boundaries, including splits at the same tick. */
internal class StageFlashWindow {
    private val recent = ArrayDeque<Long>()
    private var tick = -1L
    private var partial = 0
    private var pieces = 0
    private var rejected = false

    /** Supply each excursion once on a common time axis. An invalid path stays rejected. */
    fun append(segment: Iterable<StageSwing>): String? {
        if (!rejected) {
            for (swing in segment.sortedBy { it.atMs }) {
                if (!admit(swing)) {
                    rejected = true
                    break
                }
            }
        }
        return if (rejected) "STAGE_FLASH_RATE" else null
    }

    private fun admit(swing: StageSwing): Boolean {
        val (time, area, change) = swing
        if (time < 0 || time < tick || area !in 0..100 || change !in 0..100) return false
        if (time != tick) {
            tick = time
            partial = 0
            pieces = 0
        }
        val impact = area * change
        if (impact <= 1000) {
            partial += impact
            if (impact > 0) pieces++
            if (partial <= 1000 || pieces < 2) return true
            partial -= 1001
            pieces -= 2
        }
        while (recent.isNotEmpty() && time - recent.first() >= 1000L) recent.removeFirst()
        if (recent.size == 3) return false
        recent.addLast(time)
        return true
    }
}
