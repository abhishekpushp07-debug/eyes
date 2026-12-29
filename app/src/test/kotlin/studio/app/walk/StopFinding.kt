package studio.app.walk

import studio.app.SlicePlayer
import studio.engine.query.InteractionView
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.sim.walk.WalkPlan
import studio.ui.testkit.audit.JourneyAudit

/**
 * What is wrong on the glass where a player has to decide: a button without a name, too small a target or one under another,
 * words that are cut off or hard to read, two answers that read the same, a word in a language that nobody chose. Each is
 * told once, by its place, never with a word of the story.
 */
internal class StopFinding(
    private val player: SlicePlayer,
    private val glass: Glass,
    private val words: Lexicon,
    scale: Float = USUAL,
) : AtStop {
    private val stages = mutableSetOf<String>()
    private val audit = JourneyAudit(stages, scale)
    private val more = mutableListOf<String>()
    private var colours = emptyMap<String, String>()
    private var dark = true

    /** What the phone says without being told a language, where the chosen one says something else. */
    private val foreign: Map<String, String> =
        Words
            .of(null)
            .snapshot()
            .filter { (key, usual) -> usual.length >= WORD && words.snapshot()[key] != usual }
            .entries
            .associate { (key, usual) -> usual to key }
            .minus(words.snapshot().values.toSet())

    override fun stop(
        plan: WalkPlan,
        answer: Int,
    ) {
        // What slides in belongs to nobody yet.
        glass.pause(ARRIVED)
        colours = plan.title.manifest.phone.tokens
        dark = plan.title.manifest.phone.dark
        look("e${plan.pack.header.episode}-${answer.inc()}", player.state.interaction)
    }

    fun look(
        stage: String,
        question: InteractionView? = null,
    ) {
        stages += stage
        audit.observe(stage, player.root, dark)
        val same =
            question
                ?.options
                .orEmpty()
                .groupBy { it.label }
                .values
                .filter { it.size > ONE }
        same.forEach { rows -> more += "$stage: answers ${rows.map { it.index.inc() }} read the same" }
        val keys = glass.shown.flatMap(Seen::words).mapNotNullTo(sortedSetOf()) { foreign[it.trim()] }
        keys.forEach { more += "$stage: \"$it\" is not in the language that the player chose" }
    }

    /** One line for each finding, in the order of the stops. */
    fun found(): List<String> {
        val seen = runCatching { audit.verify(colours) }.exceptionOrNull()
        return (more + seen?.message?.lines().orEmpty()).map(::sentence).distinct()
    }

    private fun sentence(line: String): String {
        val (mark, said) = SAID.entries.firstOrNull { (mark, _) -> mark in line } ?: return line
        return line.replace(mark, ": $said")
    }

    private companion object {
        const val USUAL = 1f
        const val ARRIVED = 480L
        const val ONE = 1

        /** Shorter ones are the same in many languages. */
        const val WORD = 4

        val SAID =
            mapOf(
                " target" to "too small to touch",
                " label" to "a button without a name",
                " image" to "a picture without a name",
                " clipped" to "words that are cut off",
                " contrast" to "words that are hard to read",
                " overlaps " to "covers another thing that can be pressed, ",
            )
    }
}
