package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.model.story.LayerKind

/** At a question about rooms the phone has a key for each recording that can be laid beside his, and for nothing else. */
internal class RoomKeys(
    private val recordings: List<Recording>,
    private val shown: Shown,
) {
    /** What he may have by [pc], on one road or on all of them. */
    fun beside(
        about: Recording,
        pc: Int,
    ): List<Recording> = others(about).filter { shown.comes(it.note, pc) }

    /** Why there is no key for an answer that names [notes]. */
    fun missing(
        about: Recording,
        notes: List<AssetId>,
        pc: Int,
    ): String? =
        when {
            others(about).none { it.note in notes } -> "is not another recording with a room to hear"
            notes.all { shown.late(it, pc) } -> "has not come by then"
            else -> null
        }

    /** One key alone is the answer. What no message brings is reported where it stands. */
    fun alone(
        about: Recording,
        right: Recording,
        pc: Int,
    ): Boolean = (others(about) - right).none { shown.carried(it.note, pc) || !shown.comes(it.note) }

    private fun others(about: Recording) =
        recordings.filter { it != about && it.bench.layers.any { layer -> layer.kind == LayerKind.ROOM } }
}
