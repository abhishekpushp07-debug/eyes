package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.model.story.LayerKind

/** At a question about rooms the phone has a key for each recording that can be laid beside his, and for nothing else. */
internal class RoomKeys(
    private val recordings: List<Recording>,
    private val shown: Shown,
) {
    /** What he may have at [pc], on one road or on all of them. Nothing where the roads cannot be counted. */
    fun beside(
        about: Recording,
        pc: Int,
    ): List<Recording> = others(about).filter { shown.comes(it.note, pc) }.takeIf { shown.counts(pc) }.orEmpty()

    /** Why there is no key for an answer that names [notes]. What no message brings is reported where it stands. */
    fun missing(
        about: Recording,
        notes: List<AssetId>,
        pc: Int,
    ): String? {
        val named = others(about).filter { it.note in notes }
        return when {
            named.isEmpty() -> "is not another recording with a room to hear"
            named.all { shown.comes(it.note) && !shown.comes(it.note, pc) } -> "has not come by then"
            else -> null
        }
    }

    /** One key alone is the answer, be it only on one of the roads. */
    fun alone(
        about: Recording,
        right: Recording,
        pc: Int,
    ): Boolean = (others(about) - right).map { it.note }.run { all(shown::comes) && !shown.carried(this, pc) }

    private fun others(about: Recording) =
        recordings.filter { it != about && it.bench.layers.any { layer -> layer.kind == LayerKind.ROOM } }
}
