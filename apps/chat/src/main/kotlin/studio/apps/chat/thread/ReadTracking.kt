package studio.apps.chat.thread

private const val NO_READ = 0

/** Incoming sequences are sorted. Read marks may fall between them, for example on an outgoing row. */
internal fun unreadAfter(
    incoming: List<Int>,
    through: Int?,
): UnreadDivider? {
    val index = incoming.binarySearch(through ?: NO_READ)
    val start = if (index < NO_READ) index.inv() else index.inc()
    val first = incoming.getOrNull(start) ?: return null
    return UnreadDivider(first.toLong(), incoming.size - start)
}
