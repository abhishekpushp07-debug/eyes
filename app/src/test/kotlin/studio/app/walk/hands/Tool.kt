package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.await
import studio.app.walk.button
import studio.engine.vm.Input
import studio.engine.vm.declared
import studio.script.model.LexKeys
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target

/** Opens the tool that the question names: from its introduction, or from the bar when the introduction was put away. */
internal fun Glass.openTool(asked: Asked) {
    val name = asked.toolName
    val first = await("the way into the tool") { button(name) ?: bar(asked) }
    press(first)
    if (!first.says(name)) press(await("the tool under its bar") { button(name) })
    pause(OPENING)
}

/** What the title calls the tool of the question. */
internal val Asked.toolName: String
    get() =
        title.manifest.vocab.tools.entries
            .firstOrNull { it.value == way }
            ?.key ?: way

/** The bar may say more than the question alone. A question may have a second one, in the conversation it came from. */
internal fun Glass.bar(asked: Asked): Seen? {
    val doors = shown.filter { it.tells(asked.question.prompt) && Can.PRESS in it.can }
    return doors.firstOrNull { it.says(asked.question.prompt) } ?: doors.firstOrNull()
}

/**
 * A board that asks for a thing folds itself away, so that the player can fetch it anywhere in the phone. One touch on the
 * question brings the board back with the list of all that he holds.
 */
internal fun Glass.openList(asked: Asked) {
    press(await("the folded board") { shown.firstOrNull { Can.PRESS in it.can && it.says(asked.question.prompt) } })
    pause(OPENING)
}

internal fun Glass.confirm(asked: Asked) =
    press(await("the button that confirms") { button(asked.words.text(LexKeys.DECISION_CONFIRM)) })

/** What the road answers with. A hand must show it on the screen, whatever the option is called. */
internal val Asked.targets: List<Target>
    get() =
        when (val answer = input) {
            is Input.Submit -> listOf(pack.interactions[answer.interaction].thing(answer.target))
            is Input.Choose -> pack.interactions[answer.interaction].options[answer.option].targets
            else -> throw Lost("\"$way\" is not answered with ${input::class.simpleName}")
        }

/** The robot may hand in a number. A player only ever has the thing itself. */
private fun InteractionDef.thing(answer: Target): Target =
    if (answer is Target.Pick) declared(answer) ?: throw Lost("The script has no such answer") else answer

/** What the list of a tool calls this answer. */
internal val Asked.name: String
    get() {
        val options = pack.interactions[question.index].options
        return label((input as? Input.Choose)?.option ?: options.indexOfFirst { targets.first() in it.targets })
    }

internal const val OPENING = 416L
