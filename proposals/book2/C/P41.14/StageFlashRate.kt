package studio.script.compiler.check

/** One possible excursion on a reachable timeline. Percentages are upper bounds, rounded up. */
internal data class StageSwing(val atMs: Long, val screenPercent: Int, val changePercent: Int)

/** A strict 10% of full screen, in any half-open second. Keep distinct cuts even at a single tick. */
internal fun stageFlashRate(swings: Iterable<StageSwing>): String? {
    val recent = ArrayDeque<Long>()
    var tick = -1L
    var partial = 0
    var pieces = 0
    for ((time, area, change) in swings.sortedBy { it.atMs }) {
        if (time < 0 || area !in 0..100 || change !in 0..100) return "STAGE_FLASH_RATE"
        if (time != tick) {
            tick = time
            partial = 0
            pieces = 0
        }
        val impact = area * change
        if (impact <= 1000) {
            partial += impact
            if (impact > 0) pieces++
            if (partial <= 1000 || pieces < 2) continue
            partial -= 1001
            pieces -= 2
        }
        while (recent.isNotEmpty() && time - recent.first() >= 1000L) recent.removeFirst()
        recent.addLast(time)
        if (recent.size > 3) return "STAGE_FLASH_RATE"
    }
    return null
}
