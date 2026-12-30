package studio.apps.evidence.custody

import androidx.compose.runtime.Immutable
import studio.engine.query.Ledgers
import studio.engine.session.TitleSession
import studio.kernel.PinId
import studio.script.model.ir.Target

/** The label of a thing: a printed form, and the hands that filled it in. Without [asked] there is nothing to press. */
@Immutable
internal data class LabelState(
    val name: String,
    val page: Ledgers.Page,
    val asked: Ledgers.Gaps? = null,
) {
    /** The stretch after line [at]. Null where two hands met in one minute. */
    fun between(at: Int): Target.Time? {
        val above = page.lines.getOrNull(at) ?: return null
        val below = page.lines.getOrNull(at.inc()) ?: return null
        return asked?.between?.find { it == Target.Time(above.at.clock, below.at.clock) }
    }

    companion object {
        /** Null while he has the thing and no paper for it. */
        fun of(
            owner: TitleSession,
            pin: PinId,
        ): LabelState? {
            val frame = owner.state.value
            val paper = owner.revealedFiles(frame)?.let { Ledgers.label(frame, it, pin) } ?: return null
            val page = Ledgers.page(frame, paper) ?: return null
            return LabelState(paper.details.name, page, Ledgers.gaps(owner, frame)?.takeIf { it.paper == paper.id })
        }
    }
}
