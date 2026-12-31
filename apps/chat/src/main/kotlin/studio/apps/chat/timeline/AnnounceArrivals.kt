package studio.apps.chat.timeline

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.apps.chat.composer.ANNOUNCEMENT_WINDOW_MS
import studio.apps.chat.composer.IncomingAnnouncements
import studio.apps.chat.composer.LocalSpeakerWords
import studio.apps.chat.composer.SpeakerWords
import studio.apps.chat.composer.announcement
import studio.apps.chat.composer.rememberIncomingAnnouncements
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.media.Transcript
import studio.engine.edit.worded
import studio.engine.query.mediaPreview
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.words.P63Words
import studio.ui.phone.media.mediaSender

private const val EMPTY = 0
private const val UNSET = -1
private const val ANNOUNCEMENT_DP = 1

/** Independent of entrance animation. Reduced motion and bursts longer than five rows still speak. */
@Composable
internal fun announceArrivals(
    playback: ChatPlayback,
    thread: ThreadId,
    messages: RevealedRows,
    player: ContactId,
) {
    val words = LocalSpeakerWords.current ?: return
    val manager = LocalContext.current.getSystemService(AccessibilityManager::class.java) ?: return
    var enabled by remember(manager) { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    if (!enabled || !LocalWindowInfo.current.isWindowFocused) return
    var announcement by remember(playback, thread) { mutableStateOf("") }
    val queue = rememberIncomingAnnouncements(words.lexicon, true) { announcement = it }
    val frame by rememberUpdatedState(messages)
    LaunchedEffect(playback, thread, queue, player) {
        val feed = SpokenRows(playback, thread, words, player) { frame.said(it)?.let(words.lexicon::saidSo) }
        snapshotFlow { frame }.collect { rows ->
            if (feed.display(rows.items, queue, DisplayClock.monotonicMs(), rows.edited)) {
                launch {
                    delay(ANNOUNCEMENT_WINDOW_MS)
                    queue.advance(DisplayClock.monotonicMs(), playback.visibleHere(thread))
                }
            }
        }
    }
    Box(Modifier.size(ANNOUNCEMENT_DP.dp).announcement(announcement))
}

/** Seed the visit with history, then read only appended messages from other people, and new words of any message, once. */
internal class SpokenRows(
    private val playback: ChatPlayback,
    private val thread: ThreadId,
    private val words: SpeakerWords,
    private val player: ContactId,
    private val echo: (Int) -> String? = { null },
) {
    private var count = UNSET
    private var tail: Int? = null
    private var reads = emptyMap<Int, String?>()
    private val heard = mutableMapOf<Int, String>()

    fun display(
        rows: List<Item>,
        queue: IncomingAnnouncements,
        now: Long,
        edited: Set<Int> = emptySet(),
    ): Boolean {
        val first = count
        val other = reworded(edited)
        val continues = first == EMPTY || (first > EMPTY && rows.getOrNull(first.dec())?.seq == tail)
        count = rows.size
        tail = rows.lastOrNull()?.seq
        if (!continues || !playback.visibleHere(thread)) {
            queue.discard()
            return false
        }
        var added = false
        for (index in first until count) {
            if (speak(rows[index], queue, now)) added = true
        }
        return other.count { tell(rows, it, queue, now) } > EMPTY || added
    }

    private fun speak(
        item: Item,
        queue: IncomingAnnouncements,
        now: Long,
    ): Boolean {
        if (item !is Item.Bubble || item.from == player || said(item.seq) == null) return false
        val sender = words.cast.mediaSender(thread, item.from) ?: return false
        queue.add(now, true) { line(LexKeys.LIVE_ANNOUNCE, item.seq, sender) }
        return true
    }

    /** The messages that stood here already and read differently now. */
    private fun reworded(edited: Set<Int>): List<Int> {
        val last = tail ?: UNSET
        val before = reads
        reads = edited.associateWith(::latest)
        return reads.filter { (seq, body) -> seq <= last && body != before[seq] }.keys.toList()
    }

    private fun tell(
        rows: List<Item>,
        seq: Int,
        queue: IncomingAnnouncements,
        now: Long,
    ): Boolean {
        val item = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.Bubble ?: return false
        val sender = words.cast.mediaSender(thread, item.from) ?: return false
        queue.add(now, true) { line(P63Words.A11Y_MESSAGE_EDITED, seq, sender) }
        return true
    }

    /** A message that changes before it was read out is read out once, with the words it has then. */
    private fun line(
        key: String,
        seq: Int,
        sender: String,
    ): String? {
        val body = said(seq)?.takeIf { it != heard[seq] } ?: return null
        heard[seq] = body
        return listOfNotNull(words.lexicon.text(key, "sender" to sender, "body" to body), echo(seq)).joinToString("\n")
    }

    private fun description(item: Item.Bubble): String? {
        val body = item.body
        if (body is Body.Text) return body.text
        if (body is Body.Media && body.kind == "voice") Transcript(body.transcript).text?.let { return it }
        return playback.session.state.value.view
            .mediaPreview(thread, item, words.lexicon)
            ?.text
    }

    /** What the message says now. Null once it is hidden or taken down. */
    private fun said(seq: Int): String? = if (playback.visibleHere(thread)) latest(seq) else null

    private fun latest(seq: Int): String? {
        val rows =
            playback.session.state.value.view
                .worded(OpContext.InThread(thread))
        val item = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.Bubble
        return item?.let(::description)
    }
}
