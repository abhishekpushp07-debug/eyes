package studio.apps.chat.media

internal data class LoopClip(
    val encodedBytes: Long?,
    val durationMs: Long?,
    val decodedBytes: Long,
) {
    val valid: Boolean
        get() =
            (encodedBytes == null || encodedBytes in MIN..BYTE_LIMIT) &&
                (durationMs == null || durationMs in MIN..TIME_LIMIT) && decodedBytes >= MIN

    private companion object {
        const val MIN = 1L
        const val BYTE_LIMIT = 2_000_000L
        const val TIME_LIMIT = 6000L
    }
}

internal enum class LoopMode { UNAVAILABLE, FIRST_FRAME, PAUSED, PLAYING }

internal interface LoopBudget {
    fun reserve(bytes: Long): Boolean

    fun release(bytes: Long)
}

/** One coordinator for all visible rows. Only the winner holds an animation reservation. */
internal class LoopCoordinator(
    private val api: Int,
    private val budget: LoopBudget,
    private val changed: (Long, LoopMode) -> Unit,
) {
    private data class Entry(
        val clip: LoopClip,
        val fraction: Float,
        var mode: LoopMode? = null,
    )

    private val rows = linkedMapOf<Long, Entry>()
    private var playing: Long? = null
    var reduceMotion = false
        set(value) {
            if (field == value) return
            field = value
            select()
        }

    fun visible(
        id: Long,
        clip: LoopClip,
        fraction: Float,
    ) {
        val prior = rows[id]
        if (prior != null && prior.clip != clip) remove(id)
        val visible = if (fraction.isFinite()) fraction.coerceIn(NONE, FULL) else NONE
        rows[id] = Entry(clip, visible, rows[id]?.mode)
        select()
    }

    fun remove(id: Long) {
        if (playing == id) stop()
        rows.remove(id)
        select()
    }

    private fun publish(
        eligible: Boolean,
        winner: Long?,
    ) {
        for ((id, row) in rows) {
            val mode =
                when {
                    !row.clip.valid -> LoopMode.UNAVAILABLE
                    id == playing -> LoopMode.PLAYING
                    !eligible || id == winner -> LoopMode.FIRST_FRAME
                    else -> LoopMode.PAUSED
                }
            setMode(id, row, mode)
        }
    }

    private fun select() {
        val eligible = api >= ANIMATED_API && !reduceMotion
        val winner =
            if (eligible) {
                rows.entries
                    .filter { it.value.clip.valid && it.value.fraction >= HALF }
                    .maxByOrNull { it.value.fraction }
                    ?.key
            } else {
                null
            }
        if (playing != winner) stop()
        if (winner != null && playing == null) {
            if (budget.reserve(rows.getValue(winner).clip.decodedBytes)) playing = winner
        }
        publish(eligible, winner)
    }

    private fun stop() {
        val id = playing ?: return
        val entry = rows.getValue(id)
        setMode(id, entry, LoopMode.PAUSED)
        budget.release(entry.clip.decodedBytes)
        playing = null
    }

    private fun setMode(
        id: Long,
        entry: Entry,
        mode: LoopMode,
    ) {
        if (mode == entry.mode) return
        entry.mode = mode
        changed(id, mode)
    }

    private companion object {
        const val ANIMATED_API = 28
        const val NONE = 0f
        const val HALF = 0.5f
        const val FULL = 1f
    }
}
