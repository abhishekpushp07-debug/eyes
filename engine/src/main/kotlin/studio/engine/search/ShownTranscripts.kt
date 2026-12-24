package studio.engine.search

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.DirectorMode
import studio.engine.query.incomingMessages
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.script.model.ir.OpContext

/** The session owns this display receipt. It is never written into a save or shared between playbacks. */
internal class ShownTranscripts {
    private val empty = persistentMapOf<Int, DisplayedText>()
    private var playback: Long? = null
    private var shown = empty

    @Synchronized
    fun snapshot(frame: SessionState): PersistentMap<Int, DisplayedText> =
        if (frame.playback == playback) shown else empty

    @Synchronized
    fun confirm(
        owner: TitleSession,
        frame: SessionState,
        item: Item.Bubble,
        text: String,
    ): Boolean {
        if (owner.state.value !== frame || !frame.readable()) return false
        val current = snapshot(frame)
        val displayed = frame.transcript(item.seq)?.takeIf { it.source === item } ?: return false
        if (current[item.seq]?.source === item) return current[item.seq]?.text == text
        val exact = displayed.shownAs(text) ?: return false
        if (owner.state.value !== frame) return false
        playback = frame.playback
        shown = current.putting(item.seq, exact)
        return true
    }

    private fun SessionState.readable(): Boolean =
        status == SessionStatus.PLAYING && !director.locked && director.gate == null &&
            director.mode != DirectorMode.PAUSED
}

private fun SessionState.transcript(seq: Int): DisplayedText? {
    val context = director.focus as? OpContext.InThread ?: return null
    if (view.incomingMessages()[context.id]?.binarySearch(seq)?.let { it >= FIRST_INDEX } != true) return null
    val rows = view.items(context)
    val row = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.Bubble ?: return null
    return DisplayedText.transcript(context, row)
}

private const val FIRST_INDEX = 0
