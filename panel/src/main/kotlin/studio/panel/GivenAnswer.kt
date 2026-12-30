package studio.panel

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.world.Item
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.CaseTable
import studio.script.model.story.FieldTable

/** What he answered, as far as it is certain. [option] is there when only one of the listed answers can have been it. */
public data class GivenAnswer(
    val result: ChoiceResult,
    val option: Int?,
)

/**
 * The engine tells no screen whether an answer was right, so that no screen can give it away. But the script knows what
 * each answer is worth, and the [reply] on the screen says which one it was. Where the two together leave a doubt there
 * is no answer here: an answer that the clock gave in his place, one that nobody replied to while others were possible,
 * a question that went away by itself. A sealed answer has none either: the story itself does not say yet whether it was
 * right, and he can read in his own file what is written about him.
 *
 * [gone] is true when the question is open no more. Before that only a reply that has begun can tell anything.
 *
 * shortcut: goes away when the engine tells the result of a question that is closed.
 */
internal fun EpisodePack.given(
    index: Int,
    reply: Item?,
    gone: Boolean,
): GivenAnswer? {
    if (isSealed(index)) return null
    val question = interactions[index]
    val clock = clockTakes(index)
    val listed = question.options.withIndex()
    val possible =
        listed.filter { it.value.beginsWith(reply) }.ifEmpty {
            if (!gone || clock != null || question.endsUnanswered) return null
            listed.filter { (_, option) -> reply == null || option.outcome.firstOrNull()?.words() == null }
        }
    if (possible.any { it.index in clock.orEmpty() }) return null
    val sure = possible.filterNot { gone && question.asksAgainAfter(it.value.result) }
    val result = sure.map { it.value.result }.distinct().singleOrNull() ?: return null
    return GivenAnswer(result, sure.singleOrNull()?.index)
}

private fun EpisodePack.isSealed(index: Int): Boolean =
    CaseTable.TABLE
        .of(this)
        ?.seals
        .orEmpty()
        .any { it.interaction == index }

/** The first thing on the screen after an answer: his own label, his own words, or what follows from them. */
private fun OptionDef.beginsWith(reply: Item?): Boolean =
    when (reply) {
        null -> false
        is Item.PlayerAction -> reply.label == label
        else -> reply.words()?.equals(outcome.firstOrNull()?.words()) ?: false
    }

/** The story can go on past it although he answered nothing, or nothing that helped him. */
private val InteractionDef.endsUnanswered: Boolean
    get() =
        when (resolve) {
            Resolution.COMMIT -> false
            Resolution.RETRY -> present == Presentation.PROOF
            Resolution.PATIENCE, Resolution.OPTIONAL -> true
        }

private fun InteractionDef.asksAgainAfter(result: ChoiceResult): Boolean =
    resolve == Resolution.RETRY && present != Presentation.PROOF && result == ChoiceResult.WRONG

/** The answers that the story takes for him when his time is up. Null when he has all the time in the world. */
private fun EpisodePack.clockTakes(index: Int): Set<Int>? {
    val line = ops.indexOfFirst { it is Op.Ask && it.interaction == index }
    val fields = direction["choice.$line"]?.takeIf { DEADLINE in it || ON_TIMEOUT in it } ?: return null
    val named = (fields[ON_TIMEOUT] as? JsonPrimitive)?.intOrNull
    val scene =
        FieldTable.TABLE
            .of(this)
            ?.scenes
            ?.get(index)
    return when {
        named != null -> setOf(named)
        scene != null -> interactions[index].options.indices.toSet()
        else -> emptySet()
    }
}

private const val DEADLINE = "deadline"
private const val ON_TIMEOUT = "onTimeout"
