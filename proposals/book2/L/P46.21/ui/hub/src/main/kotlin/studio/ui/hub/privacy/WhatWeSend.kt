package studio.ui.hub.privacy

import studio.services.core.telemetry.BatchId
import studio.services.core.telemetry.EpisodeBegan
import studio.services.core.telemetry.EpisodeEnded
import studio.services.core.telemetry.EventJson
import studio.services.core.telemetry.ReportLanguage

// Read only the compact P46.09 layout. Never render an unknown payload as arbitrary text.
private val header = Regex(
    """\{"id":"([0-9a-f]{32})","day":(0|[1-9][0-9]{0,9}),"appVersion":(0|[1-9][0-9]{0,9}),""" +
        """"titleVersion":(0|[1-9][0-9]{0,9}),"language":"([A-Za-z]+)","events":\["""
)

internal fun fieldsForDisplay(id: BatchId, bytes: ByteArray): List<String>? {
    if (bytes.size !in 1..32768) return null
    val text = bytes.decodeToString()
    val prefix = header.matchAt(text, 0) ?: return null
    val values = prefix.groupValues
    fun hex(n: Long) = n.toULong().toString(16).padStart(16, '0')
    if (values[1] != hex(id.high) + hex(id.low)) return null
    if ((2..4).any { values[it].toIntOrNull() == null }) return null
    if (ReportLanguage.entries.none { it.name == values[5] }) return null
    if (text.length < prefix.value.length + 4) return null
    if (!text.endsWith("}]}") || !text.startsWith("{", prefix.value.length)) return null
    val rows = text.substring(prefix.value.length + 1, text.length - 3).split("},{")
    val events = rows.map { EventJson.decode("{$it}") ?: return null }
    val first = events.first() as? EpisodeBegan ?: return null
    if (events.last() !is EpisodeEnded) return null
    if (events.any { it.title != first.title || it.episode != first.episode }) return null

    // Line breaks are the only presentation change. Each field stays in wire order.
    return text.replace(",", ",\n").replace("[{", "[\n{").replace("]}", "\n]}").lines()
}
