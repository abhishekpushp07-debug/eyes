package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.await
import studio.app.walk.button
import studio.app.walk.find
import studio.script.model.LexKeys
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Target
import studio.script.model.words.P58Words

/** The answer stands somewhere in the phone. The player goes there, marks it and says that this is it. */
internal fun Glass.showWhereItStands(
    asked: Asked,
    target: Target,
) {
    offer(asked, target)
    confirm(asked)
}

/** He has marked it, and the phone asks once more. */
internal fun Glass.offer(
    asked: Asked,
    target: Target,
) {
    aside(asked)
    if (target is DetailTarget) {
        detail(asked, target)
    } else {
        line(asked, target)
        press(await("the button beside the line") { button(asked.words.text(LexKeys.EVIDENCE_USE)) })
    }
    // The phone asks once more, and does not take a double tap for a yes.
    pause(OPENING)
}

/**
 * The introduction of the tool is in the way of the phone. It comes once he can have read what stands there, wherever he is
 * by then, so every look asks for it. Who touches the line of the question before that has seen it, and the second touch
 * folds the line up again.
 */
internal fun Glass.aside(asked: Asked) {
    pause(OPENING)
    repeat(TWICE) {
        val next = await("the line of the question or its introduction") { introduction(asked) ?: bar(asked) }
        if (introduction(asked) != null) return back().also { pause(OPENING) }
        press(next)
        pause(OPENING)
    }
}

/** The unfolded line has a button of the same name, but no sheet that can be put away. */
private fun Glass.introduction(asked: Asked): Seen? =
    if (shown.any { Can.DISMISS in it.can }) button(asked.toolName) else null

/** The sheet of a picture, and on it the line with the right label. */
private fun Glass.detail(
    asked: Asked,
    target: DetailTarget,
) {
    val picture =
        asked.gallery()?.pictures?.firstOrNull { taken -> taken.frames.any { it.asset == target.asset } }
            ?: throw Lost("The picture is not on this phone")
    val shows =
        picture.cover.art
            ?.picture
            ?.alt
            .orEmpty()
    asked.open(PHOTOS)
    press(find("the picture \"$shows\"") { it.tells(shows) && Can.PRESS in it.can })
    pause(OPENING)
    press(await("the button for its details") { button(asked.words.text(P58Words.DETAILS)) })
    pause(OPENING)
    val label = asked.words.text(target.field.label)
    press(find("the line \"$label\"") { it.says(label) && Can.PRESS in it.can })
}

/** A row of a log or a line of a paper, in the file that holds it. */
private fun Glass.line(
    asked: Asked,
    target: Target,
) {
    val (name, words) = asked.passage(target)
    asked.open(FILES)
    press(find("the paper \"$name\"") { it.says(name) && Can.PRESS in it.can })
    pause(OPENING)
    press(find("the line \"$words\"") { Can.PRESS in it.can && it.isRow(words) })
    pause(OPENING)
}

/** A log is drawn in columns, a paper in one piece. */
private fun Seen.isRow(whole: String) = this.words.any { it.isNotBlank() } && this.words.all { it.trim() in whole }

private val String.label: String
    get() =
        when (this) {
            "made" -> P58Words.MADE
            "sent" -> P58Words.SENT
            "device" -> P58Words.DEVICE
            "place" -> P58Words.PLACE
            "edited" -> P58Words.EDITED
            else -> throw Lost("A picture says nothing about \"$this\"")
        }

private const val TWICE = 2
private const val PHOTOS = "photos"
private const val FILES = "files"
