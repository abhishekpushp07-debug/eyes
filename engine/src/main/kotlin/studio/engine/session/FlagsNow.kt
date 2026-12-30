package studio.engine.session

import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonState
import studio.kernel.FlagId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

private const val NO_HINTS = 0

/**
 * The finished evening number [episode] in the flags of the script as it is installed, or of none when its [pack] is gone.
 * [left] is what his answers leave in it, with all that he had before, or null when they do not fit it any more.
 */
internal class FlagsNow(
    pack: EpisodePack?,
    season: SeasonState,
    episode: Int,
    left: Set<FlagId>?,
) {
    private val held = season.carryFor(episode).flags
    private val offered =
        pack?.interactions.orEmpty().flatMapTo(mutableSetOf()) { def -> def.options.flatMap { it.flags } }
    private val asked =
        pack
            ?.ops
            .orEmpty()
            .filterIsInstance<Op.JumpUnless>()
            .flatMap { it.expr.flags } - held

    /** Something that he did there has another name now, or none. Of a pack that is gone nobody can say so. */
    private val renamed = pack != null && !offered.containsAll(season.results[episode.dec()].flags - held)

    /** What he may have done there. Answers that do not fit say nothing, as long as every old name is still known. */
    private val his: Set<FlagId> = left ?: offered.takeIf { renamed }.orEmpty()

    /**
     * Whether nobody can say any more which way this evening went. After an update the script may ask for a flag that he
     * does not hold although his answers on the evenings [before] leave it now, or for one that nobody leaves although
     * something he did has lost its name. Both may be another name for what he holds, and then the script would tell him a
     * road that he never went.
     */
    fun areInDoubt(before: List<FlagsNow>): Boolean {
        val lost = before.any { it.renamed }
        return asked.any { flag ->
            before.any { flag in it.his } ||
                (lost && (before + this).none { flag in it.offered })
        }
    }
}

/**
 * Whether the script still means the same by what was answered. An option is known by its number alone, so two that changed
 * places show only in what they leave behind. An update may leave more behind than before, but nothing may be missing. A flag
 * that no option leaves any more has got another name or is gone, and tells nothing of his answers. How many hints there were
 * to take is the writer's.
 */
internal fun EpisodeResult.tells(
    old: EpisodeResult,
    pack: EpisodePack,
): Boolean {
    val known = pack.interactions.flatMapTo(mutableSetOf()) { question -> question.options.flatMap { it.flags } }
    return answers() == old.answers() && flags.containsAll(old.flags.filter { it in known })
}

private fun EpisodeResult.answers() = attempts.map { it.copy(hints = NO_HINTS) }
