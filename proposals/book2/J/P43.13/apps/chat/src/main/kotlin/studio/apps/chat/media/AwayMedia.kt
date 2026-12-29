package studio.apps.chat.media

import studio.media.image.PreviewFirst

/** The writer supplies one fitted, already revealed conversation. Closed threads keep their own stub. */
data class FittedDay(val title: String, val season: String, val episode: Int, val version: Int, val hash: String)
data class PictureOffer(val day: FittedDay, val unit: String, val bytes: Long)
data class IndexedPreview(val day: FittedDay, val frame: PreviewFirst.Frame<*>)

sealed interface Retained {
    val words: String
    data class Message(override val words: String) : Retained
    data class Photo(override val words: String, val asset: String) : Retained
    data class Voice(override val words: String, val writtenLength: String) : Retained
    data class Paper(override val words: String) : Retained
    data class ScanReader(override val words: String) : Retained
    data class Pin(override val words: String, val title: String) : Retained
}

class AwayMedia private constructor(
    val day: FittedDay,
    private val projection: List<Row>,
    private val target: PictureOffer?,
    private val installed: () -> FittedDay?,
) {
    /** The writer replaces the fitted object even for a byte-identical reinstallation. */
    val rows get() = if (installed() === day) projection else emptyList()
    val offer get() = target?.takeIf { installed() === day }
    class Row internal constructor(val content: Retained, val frame: PreviewFirst.Frame<*>?, val awayMark: String?)
    private var spent = false

    /** Search only the visible projection. The caller supplies the ordinary text matcher. */
    fun find(current: () -> AwayMedia?, matches: (String) -> Boolean): List<Row> {
        fun valid(): Boolean {
            if (spent) return false
            if (current() !== this || installed() !== day) spent = true
            return !spent
        }
        if (!valid()) return emptyList()
        val hits = rows.filter {
            val text = it.content
            val hit = matches(text.words)
            if (!valid()) return emptyList()
            if (hit || text !is Retained.Pin) hit else {
                val titleHit = matches(text.title)
                if (!valid()) return emptyList()
                titleHit
            }
        }
        return hits
    }

    /** Route an offer only. No download, mobile permission or episode access is granted here. */
    fun press(row: Row, current: () -> AwayMedia?, route: (AwayMedia, PictureOffer) -> Unit): Boolean {
        if (spent || row.frame == null) return false
        val target = offer ?: return false
        if (rows.none { it === row }) return false
        spent = true
        if (current() !== this || installed() !== day) return false
        route(this, target)
        return true
    }

    companion object {
        fun show(
            day: FittedDay,
            finished: Boolean,
            playing: Boolean,
            removalSettled: Boolean,
            conversation: List<Retained>,
            index: Map<String, IndexedPreview>,
            awayMark: String,
            offer: PictureOffer?,
            installed: () -> FittedDay?,
        ): AwayMedia? {
            if (installed() !== day || !finished || playing || !removalSettled || day.episode < 1 || day.version < 1 ||
                day.title.isBlank() || day.season.isBlank() || day.hash.isBlank()) return null
            val matching = offer?.takeIf { it.day === day && it.unit.isNotBlank() && it.bytes in 1..60_000_000 }
            val rows = buildList {
                for (item in conversation) {
                    if (item.words.isBlank() || item is Retained.Voice && item.writtenLength.isBlank() ||
                        item is Retained.Pin && item.title.isBlank()) return null
                    val frame = if (item is Retained.Photo) {
                        val (edition, image) = index[item.asset] ?: return null
                        if (edition !== day || image.assetId != item.asset || item.asset.isBlank() ||
                            image.preview == null || image.image != null || image.broken || image.placeholder ||
                            awayMark.isBlank()) return null
                        image
                    } else null
                    add(Row(item, frame, frame?.let { awayMark }))
                }
            }
            return AwayMedia(day, rows, matching, installed).takeIf { installed() === day }
        }
    }
}
