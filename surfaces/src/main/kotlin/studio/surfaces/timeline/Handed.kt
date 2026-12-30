package studio.surfaces.timeline

import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Gap
import studio.script.model.words.P67Words

/** What he can hand in: a silence, or two things that do not go together. [gap] is there only for a silence. */
internal class Handed(
    val target: Target,
    val gap: Gap? = null,
)

/** Null while he has nothing in his hand that he could hand in. */
internal val NightMarks.handed: Handed? get() = silence?.quiet?.handed() ?: holding.things.handed()

internal fun Quiet.handed(): Handed = Handed(gap.answer, gap)

/** Two sides of one paper are one thing, and one thing contradicts nobody. */
internal fun List<Thing>.handed(): Handed? {
    val sources = mapTo(mutableSetOf()) { it.fact.source }
    return if (sources.size == PAIR) Handed(SetOf(sources)) else null
}

/** What the tool does with what he holds. With a question he hands it in, without one a paper opens. */
internal class NightDeeds(
    private val give: ((Handed) -> Unit)? = null,
    private val open: ((Target, Int?) -> Unit)? = null,
) {
    fun of(
        handed: Handed?,
        things: List<Thing>,
    ): NightDeed? {
        val one = things.singleOrNull()
        return when {
            give != null && handed != null -> NightDeed(P67Words.SHOW_THIS) { give(handed) }
            open != null && one != null -> NightDeed(P67Words.OPEN) { open(one.fact.source, one.note.line) }
            else -> null
        }
    }
}

internal class NightDeed(
    val word: String,
    val act: () -> Unit,
)

private const val PAIR = 2
