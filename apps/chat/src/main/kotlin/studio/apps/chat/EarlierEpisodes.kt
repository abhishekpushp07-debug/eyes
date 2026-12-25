package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.media.RIDE_SHARE
import studio.apps.chat.media.RIDE_UPDATE
import studio.engine.session.HistoryItem
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body

private const val FIRST_EPISODE = 1
private const val FIRST_ROW = 1

internal val ChatPlayback.hasEarlierEpisodes: Boolean
    get() = session.state.value.episode.episode > FIRST_EPISODE

/** History can include the current reveal prefix, and a restart can revisit a completed episode. */
internal suspend fun ChatPlayback.earlierEpisodes(thread: ThreadId): List<HistoryItem> {
    val frame = session.state.value
    val number = frame.episode.episode
    if (!owns(frame) || number <= FIRST_EPISODE) return emptyList()
    val rows = session.history(thread)
    if (!owns(session.state.value)) return emptyList()
    // The engine replays the identical title seeds (negative local IDs) in every episode.
    return rows.filter { it.history && it.episode < number && it.item.seq >= FIRST_ROW }
}

/** Resolve the prefix before positioning the list so old messages never count as arrivals. */
@Composable
internal fun rememberEarlierEpisodes(
    playback: ChatPlayback?,
    thread: ThreadId,
): List<HistoryItem>? {
    if (playback?.hasEarlierEpisodes != true) return emptyList()
    var rows by remember(playback, thread) { mutableStateOf<List<HistoryItem>?>(null) }
    LaunchedEffect(playback, thread) { rows = playback.earlierEpisodes(thread) }
    return rows
}

/** An old attachment belongs to a different pack. Never resolve its local address in the active episode. */
internal fun Body.earlierText(words: Lexicon): String =
    when (this) {
        is Body.Text -> text
        is Body.Doc -> name
        is Body.Forward -> what
        is Body.Media -> caption.ifBlank { words.text(LexKeys.NOTICE_MEDIA) }
    }

/** Archive events cannot claim a new card, consult today's ride, or resolve a pin in the live inventory. */
internal fun Item.earlierEvent(words: Lexicon): String? =
    when (this) {
        is Item.CardEarned -> {
            text
        }

        is Item.PinDrop -> {
            words.text(LexKeys.EVIDENCE_TITLE)
        }

        is Item.Pill -> {
            when (event.kind) {
                RIDE_SHARE, RIDE_UPDATE, "msg.media" -> {
                    event.fields["label"] ?: event.fields["text"] ?: event.fields["desc"]
                        ?: words.text(LexKeys.NOTICE_MEDIA)
                }

                else -> {
                    null
                }
            }
        }

        else -> {
            null
        }
    }
