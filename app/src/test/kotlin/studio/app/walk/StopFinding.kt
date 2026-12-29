package studio.app.walk

import studio.app.SlicePlayer
import studio.sim.walk.WalkPlan
import studio.ui.testkit.audit.JourneyAudit

/**
 * What is wrong on the glass where a player has to decide: a button without a name, too small a target or one under another,
 * words that are cut off, two answers that read the same. Each is told once, by its place, never with a word of the story.
 */
internal class StopFinding(
    private val player: SlicePlayer,
    scale: Float = USUAL,
) : AtStop {
    private val stages = mutableSetOf<String>()
    private val audit = JourneyAudit(stages, scale)
    private val twins = mutableListOf<String>()
    private var colours = emptyMap<String, String>()

    override fun stop(
        plan: WalkPlan,
        answer: Int,
    ) {
        val stage = "e${plan.pack.header.episode}-${answer.inc()}"
        stages += stage
        colours = plan.title.manifest.phone.tokens
        audit.observe(stage, player.root, player.title.manifest.phone.dark)
        val options =
            player.state.interaction
                ?.options
                .orEmpty()
        val same = options.groupBy { it.label }.values.filter { it.size > ONE }
        same.forEach { rows -> twins += "$stage answers ${rows.map { it.index.inc() }} read the same" }
    }

    /** One line for each finding, in the order of the stops. */
    fun found(): List<String> {
        val seen = runCatching { audit.verify(colours) }.exceptionOrNull()
        return (twins + seen?.message?.lines().orEmpty()).distinct()
    }

    private companion object {
        const val USUAL = 1f
        const val ONE = 1
    }
}
