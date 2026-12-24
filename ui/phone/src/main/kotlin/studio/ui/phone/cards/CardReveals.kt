package studio.ui.phone.cards

import studio.engine.director.DirectorMode
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.CardId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.ui.phone.shell.PhoneInstallation

internal fun PhoneInstallation.cardReveals(emit: (String) -> Unit): CardReveals? {
    if (title.manifest.cardSeries.isEmpty()) return null
    return CardReveals(owner, title.cast.threads.map { OpContext.InThread(it.id) }, emit)
}

/** One playback owns earning effects. Scrolling a row back into view must never earn it again. */
internal class CardReveals(
    private val session: TitleSession,
    threads: Iterable<OpContext.InThread>,
    private val signal: (String) -> Unit,
) {
    private val playback = session.state.value.playback
    private val feed = PlaybackCards(session, threads)
    private var focus = session.state.value.director.focus
    private val waiting = mutableSetOf<EarnedCard<CardId>>()

    suspend fun observe() {
        session.state.collect { refresh() }
    }

    /** A newly mounted row and the phone collector may run in either order on the UI thread. */
    fun claim(
        thread: ThreadId,
        card: EarnedCard<CardId>,
        cue: String,
    ): Boolean {
        refresh()
        val frame = session.state.value
        val screen = frame.director
        val live = frame.status == SessionStatus.PLAYING || frame.status == SessionStatus.EPISODE_ENDED
        val visible = !screen.locked && screen.focus == OpContext.InThread(thread)
        val active = screen.mode != DirectorMode.PAUSED && screen.gate == null
        if (!live || !visible || !active || !waiting.remove(card)) return false
        fallbackCue(cue)
        return true
    }

    private fun fallbackCue(cue: String) {
        signal(cue)
        signal("confirm")
    }

    private fun refresh() {
        val state = session.state.value
        val current = state.director.focus
        if (current != focus || state.director.locked || state.playback != playback) waiting.clear()
        focus = current
        if (state.playback != playback) return
        feed.refresh { card, moment ->
            if (moment == CardMoment.FLIP) waiting.add(card)
        }
    }
}
