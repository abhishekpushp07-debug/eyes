package studio.ui.phone.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.phone.Phones
import studio.kernel.StoryInstant
import studio.script.model.parsePhoneColor
import studio.script.model.story.Device
import studio.ui.kit.Studio
import studio.ui.phone.shell.PhoneInstallation

/** The story says whose phone it is, the page inside is that phone. A title that is one phone gets its page as it is. */
@Composable
internal fun phoneInHand(
    installation: PhoneInstallation,
    minute: State<StoryInstant?>,
    locked: () -> Boolean,
    clock: TextStyle,
    page: @Composable () -> Unit,
) {
    val session = installation.owner
    val phones = remember(installation) { Phones.all(installation.title).associateBy { it.id } }
    val hands = remember(session) { session.state.map(Phones::inHand).distinctUntilChanged() }
    // The lock, the hour and the hand have a listener each, and a frame may lie between them. Whichever hears of a change
    // first, the session says whose phone it is. So the new lock screen never stands bright before the dark.
    val told = hands.collectAsState(null).value
    val hand = remember(told, locked(), minute.value) { Phones.inHand(session.state.value) } ?: return page()
    val turn = PhoneTurn(hand.since, phones[hand.phone].look(Studio.colors.accent), minute.value)
    val play = remember(installation) { HandOverPlay(turn) }
    play.follow(turn, Studio.motion.reduced)
    HandOver(play, clock, page)
}

/** The binding has no colour for a case yet. The accent of the phone stands in for it. */
private fun Device?.look(fallback: Color): PhoneLook {
    val accent =
        this
            ?.profile
            ?.tokens
            ?.get("accent")
            ?.let(::parsePhoneColor)
    return PhoneLook(accent?.let { Color(it) } ?: fallback)
}
