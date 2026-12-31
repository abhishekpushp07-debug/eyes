package studio.apps.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import studio.engine.director.Pace
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.kernel.Graphemes
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import kotlin.math.abs

private const val HERE = 1
private const val NONE = 0
private const val PARTS = 3
private const val SECOND_MS = 1_000.0
private const val AT_ONCE = 0L

/** The writer's words stand in the composer of one of the conversations they can go to. [others] is how many more ways there are. */
internal data class ChannelField(
    val words: String,
    val here: Target.Thread,
    val others: Int,
)

/** Null when these words cannot be sent from [thread]: then the question is asked on the sheet alone. */
internal fun SessionState.channelField(thread: ThreadId): ChannelField? {
    val channel = Watch.channel(this) ?: return null
    val here = Target.Thread(thread)
    if (here !in channel.ways) return null
    return ChannelField(channel.words, here, channel.ways.size - HERE)
}

/** As fast as the player types everywhere else. */
internal fun TitlePack.letterMs(pace: Pace): Long {
    val player = cast.contacts.first { it.kind == ContactKind.ME }
    val each = SECOND_MS / player.typing.cps
    return when (pace) {
        Pace.NORMAL -> each.toLong()
        Pace.FAST -> (each * manifest.pacing.fastTypingMultiplier).toLong()
        Pace.INSTANT -> AT_ONCE
    }
}

/**
 * He notices the second "online", and he stops typing: while the sign stands, the words come only to about a third. The rest
 * stands pale, and his next touch sends all of them, as ever. When it goes they type on. What he has read is never taken
 * back, and without a sign everything is there at once.
 */
@Composable
internal fun typedUntilTheSign(
    words: String,
    signed: Boolean,
    letterMs: Long,
): State<ComposerState> {
    val letters = remember(words) { Graphemes.split(words) }
    val stop = remember(letters) { letters.stop() }
    val goal = if (signed) stop else letters.size
    val still = Studio.reduceMotion || letterMs == AT_ONCE
    val typed = remember(words) { mutableIntStateOf(if (signed && !still) NONE else goal) }
    LaunchedEffect(typed, goal, still) {
        if (still) typed.intValue = maxOf(typed.intValue, goal)
        while (typed.intValue < goal) {
            delay(letterMs)
            typed.intValue++
        }
    }
    return remember(typed, signed) {
        derivedStateOf<ComposerState> {
            val all = typed.intValue >= letters.size
            if (all && !signed) return@derivedStateOf ComposerState.Ready(words)
            ComposerState.Composing(words, typed.intValue, whole = true)
        }
    }
}

/** The end of a word that is nearest to a third of the letters. Before the first word when there is only one. */
private fun List<String>.stop(): Int =
    indices.filter { it == NONE || this[it].isBlank() }.minByOrNull { abs(it - size / PARTS) } ?: NONE

/** What is spoken instead of "Send". The other button is not there when nothing stands behind it. */
internal fun ChannelField.send(
    lexicon: Lexicon,
    name: String,
): String = lexicon.text(P53Words.SEND_HERE, "name" to name)

internal fun ChannelField.another(lexicon: Lexicon): String? =
    if (others > NONE) lexicon.text(P53Words.SEND_ANOTHER, "count" to "$others") else null

/** The words are sent and wait here only for the story. The director types nobody's message a second time. */
internal fun SessionState.sentTo(thread: ThreadId): ComposerState.Ready? =
    Watch.onTheWay(this)?.takeIf { it.thread == thread }?.let { ComposerState.Ready(it.words) }
