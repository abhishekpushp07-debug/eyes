package studio.media.video.host.rules

internal const val NO_FRAME: Int = -1
private const val PATIENCE_MS = 2_000L
private const val NEVER = 0L

/**
 * Seeks under a finger. One is on its way, the newest waits behind it, all between are dropped, and the last always
 * lands on its frame.
 */
internal class LastSeek(
    private val nowMs: () -> Long,
    private val send: (Int) -> Unit,
) {
    private var wanted = NO_FRAME
    private var sent = NO_FRAME
    private var since = NEVER

    /** The picture is still that of an older place. */
    val busy: Boolean get() = sent != NO_FRAME

    /** A decoder that takes this long will not answer any more. */
    val late: Boolean get() = busy && nowMs() - since > PATIENCE_MS

    fun to(frame: Int) {
        wanted = frame
        if (!busy) go()
    }

    /** The film stands on [frame] and shows it. */
    fun stand(frame: Int) {
        wanted = frame
        sent = NO_FRAME
    }

    /** A picture has come. While the film runs any will do, unless the one that was asked for is overtaken. */
    fun shown(
        frame: Int,
        running: Boolean,
    ) {
        val landed = sent
        sent = NO_FRAME
        when {
            landed != NO_FRAME && landed != wanted -> go()
            running -> wanted = NO_FRAME
            landed == NO_FRAME && wanted != NO_FRAME && wanted != frame -> go()
        }
    }

    private fun go() {
        sent = wanted
        since = nowMs()
        send(wanted)
    }
}
