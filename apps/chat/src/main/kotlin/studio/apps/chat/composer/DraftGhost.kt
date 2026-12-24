package studio.apps.chat.composer

import studio.kernel.Graphemes

private const val START = 0L
private const val MINIMUM = 1L
private const val DELETE_SPEED = 3L

internal enum class DraftPhase { TYPING, REST, DELETING, EMPTY }

internal data class DraftFrame(
    val phase: DraftPhase,
    val composer: ComposerState.Ghost,
    val lit: Char?,
)

/** A read-only sample of the director's active time. Touch and hurry have no path to this clock. */
internal class DraftGhost(
    private val text: String,
    perClusterMs: Long,
    restMs: Long,
    private val spoken: (String) -> String,
) {
    private val clusters = Graphemes.count(text)
    private val interval = perClusterMs.coerceAtLeast(MINIMUM)
    private val typedAt = clusters * interval
    private val deletingAt = typedAt + restMs.coerceAtLeast(START)
    private val emptyAt = deletingAt + (typedAt + DELETE_SPEED - MINIMUM) / DELETE_SPEED
    private var announced = false

    fun sample(activeMs: Long): DraftFrame {
        val time = activeMs.coerceAtLeast(START)
        val phase =
            when {
                time < typedAt -> DraftPhase.TYPING
                time < deletingAt -> DraftPhase.REST
                time < emptyAt -> DraftPhase.DELETING
                else -> DraftPhase.EMPTY
            }
        val count =
            when (phase) {
                DraftPhase.TYPING -> (time / interval).toInt()
                DraftPhase.REST -> clusters
                DraftPhase.DELETING -> clusters - ((time - deletingAt) * DELETE_SPEED / interval).toInt()
                DraftPhase.EMPTY -> START.toInt()
            }
        val visible = Graphemes.take(text, count)
        return DraftFrame(phase, ComposerState.Ghost(visible, null), keyAt(time, visible, count))
    }

    private fun keyAt(
        time: Long,
        visible: String,
        count: Int,
    ): Char? {
        // The last cluster first becomes visible at the start of the rest, even for one-key drafts.
        if (time >= typedAt && (count < clusters || time - typedAt >= interval)) return null
        return visible.lastOrNull()?.takeUnless { it.isSurrogate() }
    }

    fun announcement(activeMs: Long): String? {
        if (announced || activeMs < typedAt) return null
        announced = true
        return spoken(text)
    }
}
