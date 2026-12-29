package studio.engine.director

import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.script.model.AttentionMode

/** Staging for one resolved span. The director alone owns progress and focus. */
internal data class SceneRun(
    val place: PlaceId,
    val spot: String?,
    val mode: Phone,
    val heading: String?,
    val attention: AttentionMode,
) {
    enum class Phone { IN_HAND, AWAY }

    sealed interface Signal
    data class SceneStarts(val place: PlaceId, val spot: String?, val mode: Phone, val heading: String?) : Signal
    data class Notice(val seq: Int, val thread: ThreadId) : Signal
    data class Reveal(val seq: Int) : Signal
    data class Banner(val seq: Int, val thread: ThreadId) : Signal
    data object SceneEnds : Signal

    private fun joins(other: SceneRun?): Boolean = other?.place == place && other.spot == spot

    /** Neighbours are the actual previous and next items on this route, after branch selection. */
    fun step(
        revealed: Int,
        previous: SceneRun?,
        next: SceneRun?,
        thread: ThreadId?,
        focus: ThreadId?,
        waitingSeq: Int? = null,
    ): List<Signal> = buildList {
        require(revealed in 0 until Int.MAX_VALUE)
        val seq = revealed + 1
        val pending = waitingSeq == seq
        if (!pending && !joins(previous)) add(SceneStarts(place, spot, mode, heading))
        val incoming = thread?.takeIf { mode == Phone.IN_HAND }
        if (incoming != null && attention == AttentionMode.FOLLOW && focus != incoming) {
            if (!pending) add(Notice(seq, incoming))
            return@buildList
        }
        add(Reveal(seq))
        if (incoming != null && attention == AttentionMode.FREE) add(Banner(seq, incoming))
        if (!joins(next)) add(SceneEnds)
    }
}
