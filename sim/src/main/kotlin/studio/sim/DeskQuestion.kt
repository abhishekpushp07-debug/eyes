package studio.sim

import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** One answer of a question. It is [placed] once a file says what the player has to touch for it. */
public class DeskAnswer internal constructor(
    public val line: SourceRef,
    public val label: String,
    public val placed: Boolean,
)

/** A question that is answered by touching something, and not by choosing words or a clue. */
public class DeskQuestion internal constructor(
    internal val number: Int,
    public val line: SourceRef,
    public val answers: List<DeskAnswer>,
)

/** Every such question of an episode, in the order of the script. */
internal fun LoweredEpisode.pointed(): List<DeskQuestion> =
    pack.interactions.withIndex().filter { it.value.present in TOUCHED }.mapNotNull { (number, asked) ->
        val at = sources.refs.getOrNull(pack.ops.indexOf(Op.Ask(number))) ?: return@mapNotNull null
        val lines = sources.options.getOrNull(number).orEmpty()
        val answers =
            asked.options.zip(lines) { option, line ->
                DeskAnswer(line, option.label, option.targets.any { it !is Target.Pick })
            }
        DeskQuestion(number, at, answers)
    }

private val TOUCHED = setOf(Presentation.TOOL, Presentation.ACTION)
