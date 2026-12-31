package studio.ui.phone.phone

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.pack.TitlePack
import studio.script.model.words.P52Words
import studio.ui.kit.Studio
import studio.ui.phone.shell.PhoneInstallation

private const val NONE = 0
private const val ONE = 1

/** What a change of phone says, in the order in which it matters. [before] is the hour of the phone that was laid down. */
internal fun Lexicon.handOver(
    title: TitlePack,
    frame: SessionState,
    past: Social.Past,
    before: StoryInstant?,
): String {
    val hour = Phones.inHand(frame)?.at ?: frame.view.storyClock
    val back = hour != null && before != null && before > hour
    return listOfNotNull(
        whose(Phones.ownerMet(title, frame, past)),
        time(hour),
        text(P52Words.TURN_BACK).takeIf { back },
        came(Phones.meanwhile(frame).conversations.sumOf { it.unread }),
    ).joinToString(" ")
}

/** What the phone says that he finds in his hand. A stranger's says nothing: there is nothing yet that he could know. */
internal fun Lexicon.found(
    title: TitlePack,
    frame: SessionState,
    past: Social.Past,
    now: StoryInstant?,
): String? =
    Phones.ownerMet(title, frame, past)?.let { owner -> listOfNotNull(whose(owner), time(now)).joinToString(" ") }

private fun Lexicon.time(hour: StoryInstant?): String? =
    hour?.let { text(P52Words.TURN_HOUR, "hour" to it.clock.format()) }

private fun Lexicon.whose(owner: Contact?): String =
    when (owner?.kind) {
        null -> text(P52Words.TURN_OTHER)
        ContactKind.ME -> text(P52Words.TURN_OWN)
        else -> text(P52Words.TURN_WHOSE, "name" to owner.name)
    }

private fun Lexicon.came(messages: Int): String? =
    when (messages) {
        NONE -> null
        ONE -> text(P52Words.TURN_ONE)
        else -> text(P52Words.TURN_MANY, "count" to "$messages")
    }

/** The name of the phone over a question that no app asks. Whom the story has not shown yet has none. */
internal fun Lexicon.phoneName(installation: PhoneInstallation): String =
    phoneName(installation.own, installation.title, installation.owner.state.value, installation.past)

/** [title] as it was compiled, and [held] as the phone in hand shows it. */
internal fun Lexicon.phoneName(
    title: TitlePack,
    held: TitlePack,
    frame: SessionState,
    past: Social.Past,
): String {
    val owner = Phones.ownerMet(title, frame, past)
    if (owner?.kind == ContactKind.ME) return text(P52Words.OWN)
    // The same name as in the line that he has heard. A title that is one phone has only the label of its owner.
    val label =
        owner?.name ?: held.manifest.phone.owner
            .takeIf { Phones.inHand(frame) == null }
    return label?.takeIf(String::isNotBlank)?.let { text(P52Words.NAMED, "name" to it) } ?: text(P52Words.UNNAMED)
}

/** The change reaches the picture and the voice in the same moment, whoever heard of it first. */
@Composable
internal fun HandOverPlay.hear(
    installation: PhoneInstallation,
    turn: PhoneTurn,
) {
    val words = Studio.lexicon
    val frame = installation.owner.state.value
    LaunchedEffect(installation) {
        installation.past = finished(installation.owner)
        val now = installation.owner.state.value
        finds(now.isOpen) { hour -> words.found(installation.own, now, installation.past, hour) }
    }
    follow(turn, Studio.motion.reduced) { before -> words.handOver(installation.own, frame, installation.past, before) }
    // The lock may be off on the glass before the session has heard of it. A line that stayed would be said again at the next one.
    LaunchedEffect(installation, line) {
        if (line == null) return@LaunchedEffect
        installation.owner.state.first { it.isOpen }
        taken()
    }
}

/** Neither a lock nor the page of a return stands before the phone. */
private val SessionState.isOpen: Boolean
    get() = !director.locked && restoredRecap == null && director.recap?.page != true

/** A frame that moves on while the finished episodes are read gives nothing, so they are asked for again. */
private suspend fun finished(session: TitleSession): Social.Past {
    while (true) {
        val frame = session.state.value
        val past = Social.past(session)
        if (session.state.value === frame) return past
    }
}

/**
 * One place for a reader from the first dark moment until the phone is taken. The line is longer than the picture, and a
 * focus that moved to the lock screen would cut it short. So the focus stays, and what it stands on learns to unlock.
 */
@Composable
internal fun handOverVoice(play: HandOverPlay) {
    val line = play.line ?: return
    val lock = play.place.lock.takeUnless { play.moving }
    if (!play.moving && lock == null) return
    key(line) {
        val reader = remember { FocusRequester() }
        LaunchedEffect(reader) {
            // A reader hears of a focus only on a place that it already knows, and it learns of a new one within a tenth of a second.
            delay(HandOverMoment.SLEEP.untilMs)
            reader.requestFocus()
        }
        val said =
            Modifier.semantics {
                contentDescription = line
                lock?.let { onClick(it.label, it.unlock) }
            }
        Box(said.fillMaxSize().focusRequester(reader).focusable())
    }
}
