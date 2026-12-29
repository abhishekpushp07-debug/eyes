package studio.ui.hub.delivery

import java.util.Collections
import kotlin.math.abs
import studio.platform.storage.Room
import studio.services.core.delivery.UnitId

data class LocalMedia(val unit: UnitId, val episodes: Set<Int>, val removable: Boolean, val historyRetained: Boolean)
data class TitleStorage(val title: String, val media: List<LocalMedia>, val finished: Set<Int>, val playing: Int?)

/** One immutable measurement per writer revision. Publish a fresh page after any change or settlement. */
class StoragePage private constructor(
    val rows: List<Row>,
    val saveBytes: Long,
    val historyBytes: Long,
    val otherBytes: Long,
    val totalBytes: Long,
) {
    class Row internal constructor(
        val unit: UnitId,
        val bytes: Long,
        val finished: Boolean,
        val removalNotice: String?,
    )

    private var spent = false

    /** Dispatch an intent only. The writer rechecks eligibility and owns cleanup and the rescan. */
    fun request(row: Row, current: () -> StoragePage?, send: (StoragePage, UnitId) -> Unit): Boolean {
        if (spent || row.removalNotice == null || rows.none { it === row }) return false
        spent = true
        if (current() !== this) return false
        send(this, row.unit)
        return true
    }

    companion object {
        /** All byte categories are disjoint and premeasured. The system figure is an independent observation. */
        fun measure(
            titles: List<TitleStorage>,
            room: Room<UnitId>,
            historyBytes: Long,
            otherBytes: Long,
            systemBytes: Long,
            removalNotice: String,
        ): StoragePage? {
            val saves = room.saveBytes()
            var total = 0L
            fun count(bytes: Long): Boolean {
                if (bytes !in 0..(Long.MAX_VALUE - total)) return false
                total += bytes
                return true
            }
            if (!count(saves) || !count(historyBytes) || !count(otherBytes) || systemBytes < 0) return null
            val names = mutableSetOf<String>()
            val seen = mutableSetOf<UnitId>()
            val rows = mutableListOf<Row>()
            for ((title, media, finished, playing) in titles) {
                if (!names.add(title) || title.isBlank() || (playing != null && playing < 1)) return null
                val completed = finished.toHashSet()
                for ((unit, included, removable, retained) in media) {
                    val episodes = included.toHashSet()
                    if (unit.title != title || !seen.add(unit) || episodes.none { it == unit.chapter } ||
                        episodes.any { it < 1 }) return null
                    val bytes = room.unitBytes(unit)
                    if (!count(bytes)) return null
                    val done = episodes.all { it in completed }
                    val eligible = done && episodes.none { it == playing } && bytes > 0 && removable && retained
                    val notice = removalNotice.takeIf { eligible && it.isNotBlank() }
                    rows += Row(unit, bytes, done, notice)
                }
            }
            if (abs(systemBytes - total) > 1_000_000) return null
            return StoragePage(Collections.unmodifiableList(rows), saves, historyBytes, otherBytes, total)
        }
    }
}
