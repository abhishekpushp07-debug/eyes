package studio.apps.social.story

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import studio.apps.social.SocialWords
import studio.script.model.words.P63Words

private const val BACK = -1
private const val ON = 1

/** The line under a story: how long it is up, or why it is still here. An empty frame says it itself. */
internal fun SocialWords.state(story: StoryFace): String {
    val life = story.life
    val time = "time" to life.until
    return when {
        story.said == null -> ""
        life.up -> under(life)
        life.kept -> this[P63Words.STORY_ONLY, time]
        else -> this[P63Words.STORY_STAYS, time]
    }
}

/** The arrows of a keyboard or of a switch turn the page. At either end they are free to move the focus. */
@Composable
internal fun Modifier.turnedByKeys(turner: Turner): Modifier = turnedBy(turner, Key.DirectionLeft, Key.DirectionRight)

@Composable
internal fun Modifier.turnedUpAndDown(turner: Turner): Modifier = turnedBy(turner, Key.DirectionUp, Key.DirectionDown)

@Composable
private fun Modifier.turnedBy(
    turner: Turner,
    back: Key,
    on: Key,
): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    return onKeyEvent { event ->
        val by =
            when (event.key) {
                back -> BACK
                on -> ON
                else -> return@onKeyEvent false
            }
        val turns = event.type == KeyEventType.KeyDown && turner.can(by)
        if (turns) turner.turn(by)
        turns
    }.focusRequester(focus).focusable()
}

/** Says whether a list is open, and opens or closes it by name. */
internal fun Modifier.unfolds(
    open: Boolean,
    turn: () -> Unit,
): Modifier =
    semantics {
        val act = {
            turn()
            true
        }
        if (open) collapse(action = act) else expand(action = act)
    }
