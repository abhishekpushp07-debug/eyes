package studio.script.compiler.report

import studio.kernel.AssetId
import studio.script.compiler.delivery.VideoUnit
import studio.script.compiler.delivery.VideoUnits

internal data class VideoReport(val passed: Boolean, val table: String)

internal fun videoBudget(episodes: List<VideoUnits>, filmBytes: Long?, release: Boolean): VideoReport {
    require(filmBytes == null || filmBytes > 0)
    require(episodes.distinctBy { it.episode }.size == episodes.size)
    var over = false
    val table = StringBuilder("episode size bytes limit heaviest(id=bytes)\n")
    fun row(label: String, unit: VideoUnit?, limit: Long) {
        val files = unit?.files.orEmpty()
        val total = files.values.sumOf { it.toBigInteger() }
        table.append("$label $total $limit")
        if (total > limit.toBigInteger()) {
            over = true
            val heaviest = files.entries.sortedWith(compareByDescending<Map.Entry<AssetId, Long>> { it.value }
                .thenBy { it.key.value }).take(2)
            table.append(" OVER")
            for ((id, bytes) in heaviest) table.append(" ${id.value}=$bytes")
        }
        table.appendLine()
    }
    for (units in episodes.sortedBy { it.episode }) {
        row("${units.episode} small", units.required, 8_000_000L)
        row("${units.episode} large", units.companion, 24_000_000L)
    }
    if (filmBytes != null) {
        val excess = filmBytes > 12_000_000L
        if (excess) over = true
        table.appendLine("title film $filmBytes 12000000" + if (excess) " OVER" else "")
    }
    return VideoReport(!release || !over, table.toString())
}
