package studio.engine.phone

import studio.engine.session.SessionState
import studio.engine.vm.matchingOption
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.LockDef
import studio.script.model.story.thing

/**
 * What the save remembers of a look at [target], or null when it remembers nothing: the way there is free, the player
 * knows the thing already, his time is over, or no such thing lies on this phone as far as the story has come.
 */
internal fun PhoneContents.looked(
    looks: List<Look>,
    target: Target,
): Target? {
    val hand = Phones.inHand(frame) ?: return null
    val examination = frame.examination(title, looks)
    if (examination?.over == true) return null
    val thing =
        when {
            // A lock counts its wrong tries on the player's own phone too, where they cost him nothing.
            target is Target.Text -> frame.askedLock()?.missed(frame, target)

            examination == null || examination.locked -> null

            else -> target.thing()?.takeIf(::holds)
        }
    return thing?.takeIf { it !in looks.during(frame.episode, hand) }
}

/** The lock in front of which the story waits right now. */
internal fun SessionState.askedLock(): LockDef? {
    val pack = view.pack ?: return null
    val index = interaction?.takeIf { it.tool == UNLOCK }?.index ?: return null
    return locksOf(pack).firstOrNull { pack.question(it) == index }
}

internal fun EpisodePack.question(lock: LockDef): Int? = (ops.getOrNull(lock.ask) as? Op.Ask)?.interaction

/** Only the right code is nobody's mistake. A wrong one costs its minutes, whether the writer has an answer for it or not. */
private fun LockDef.missed(
    frame: SessionState,
    typed: Target.Text,
): Target? {
    val pack = frame.view.pack ?: return null
    val question = pack.question(this)?.let(pack.interactions::getOrNull) ?: return null
    val opens = question.matchingOption(typed)?.let { question.options[it].result == ChoiceResult.RIGHT } == true
    return if (opens || !pad.takes(typed.folded)) null else wrongTry(typed.folded)
}

internal const val UNLOCK: String = "unlock"
