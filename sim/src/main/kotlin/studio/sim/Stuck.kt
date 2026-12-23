package studio.sim

import studio.kernel.EpisodeId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target

internal enum class Trouble {
    SOFT_LOCK,
    LIVELOCK,
    LOST_OPPORTUNITY,
    MISSABLE,
}

internal data class Location(
    val episode: EpisodeId,
    val op: Int,
    val source: SourceRef,
) {
    constructor(id: EpisodeId, op: Int, episode: LoweredEpisode) : this(id, op, episode.sources.refs[op])
}

internal data class Finding<I : Any>(
    val trouble: Trouble,
    val location: Location,
    val journal: List<I>,
) {
    val blocking: Boolean get() = trouble != Trouble.MISSABLE
}

internal data class PinRoutes(
    val blocking: Boolean,
    val resolving: List<Set<PinId>>,
    val obtainable: Set<PinId>,
) {
    /** A free option or a still-obtainable evidence set rules out this diagnosis. */
    fun lost(): Boolean = resolving.isNotEmpty() && resolving.none { obtainable.containsAll(it) }

    companion object {
        /** The VM supplies route-obtainable evidence. Grouped pins and targets are alternatives. */
        fun from(
            question: InteractionDef,
            blocking: Boolean,
            obtainable: Set<PinId>,
            aliases: Map<PinId, PinId> = emptyMap(),
        ): PinRoutes {
            val proof = question.present == Presentation.PROOF
            val anyAnswer = !proof && question.resolve == Resolution.COMMIT
            val resolving =
                question.options
                    .filter { anyAnswer || it.result == ChoiceResult.RIGHT }
                    .flatMap { alternatives(it, proof) }
            val sources = obtainable.mapTo(mutableSetOf()) { aliases[it] ?: it }
            return PinRoutes(blocking && !proof, resolving, sources)
        }

        private fun alternatives(
            option: OptionDef,
            proof: Boolean,
        ): List<Set<PinId>> {
            if (proof) return option.pins.map { setOf(it) }
            if (option.targets.isEmpty()) return listOf(emptySet())
            return option.targets.map { target ->
                if (target is Target.Pin) setOf(target.id) else emptySet()
            }
        }
    }
}

internal object Stuck {
    fun <I : Any> inspect(
        location: Location,
        journal: List<I>,
        stop: Stop?,
        routes: PinRoutes? = null,
    ): Finding<I>? {
        val reason =
            when {
                stop == Stop.ENDED || stop == Stop.FAULTED -> null
                stop == Stop.BUDGET -> Trouble.LIVELOCK
                routes?.lost() == true && routes.blocking -> Trouble.LOST_OPPORTUNITY
                stop == Stop.SOFT_LOCK -> Trouble.SOFT_LOCK
                routes?.lost() == true -> Trouble.MISSABLE
                else -> null
            }
        return reason?.let { Finding(it, location, journal.toList()) }
    }
}
