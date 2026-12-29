package studio.engine.session

import studio.engine.director.Director
import studio.engine.director.RevealedWorld
import studio.engine.files.RevealedFiles
import studio.engine.search.DisplayedText
import studio.engine.world.Item
import studio.kernel.ThreadId

enum class SessionStatus { PLAYING, CLOSED }
class SessionState(
    val playing: Boolean = true,
    val view: RevealedWorld = RevealedWorld(),
    val director: Director = Director(),
    val playback: Long = 1L,
    val episode: Episode = Episode(1),
) {
    val status = if (playing) SessionStatus.PLAYING else SessionStatus.CLOSED
}

class Episode(val episode: Int)
class HistoryItem(val history: Boolean, val episode: Int, val item: Item, val seq: Int)
class Frame(var value: SessionState)

class TitleSession(val state: Frame, var visible: RevealedFiles?) {
    internal val shownTranscripts = Receipts()
    internal fun fileProjection(frame: SessionState) = visible.takeIf { state.value === frame }
    var earlier: suspend (ThreadId) -> List<HistoryItem> = { error("no history") }
    suspend fun history(thread: ThreadId): List<HistoryItem> = earlier(thread)
    fun show(context: studio.engine.world.Ctx, item: Item.Bubble, text: String) {
        val receipt = checkNotNull(DisplayedText.transcript(context, item)?.shownAs(text))
        shownTranscripts.entries = shownTranscripts.entries + (item.seq to receipt)
    }
}

internal class Receipts {
    var entries = emptyMap<Int, DisplayedText>()
    fun snapshot(frame: SessionState) = entries
}
