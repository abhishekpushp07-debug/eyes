package studio.ui.phone.cards

import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.CardId
import studio.script.model.ir.OpContext

/** One phone subscription. A remount seeds the shelf without replaying prior rewards. */
internal class PlaybackCards(
    private val session: TitleSession,
    contexts: Iterable<OpContext>,
) {
    private val sources = contexts.distinct()
    private val current get() = session.state.value
    private var playback: Long
    private var feed: CardFeed

    init {
        val snapshot = current
        playback = snapshot.playback
        feed = CardFeed(sources, snapshot.view)
    }

    fun shelf(series: CardId): List<EarnedCard<CardId>> {
        val state = current
        if (state.playback != playback || !state.live()) return emptyList()
        return feed.shelf(series)
    }

    /** Always read the most recent publication, even if an old collection resumes late. */
    fun refresh(deliver: (EarnedCard<CardId>, CardMoment) -> Unit) {
        val state = current
        if (!state.live()) return
        if (state.playback != playback) {
            playback = state.playback
            feed = CardFeed(sources)
        }
        feed.updateWhile(state, { current.ready(state.playback) }, deliver)
    }

    private fun SessionState.ready(expected: Long): Boolean {
        if (playback != expected || !live()) return false
        return director.mode != DirectorMode.PAUSED && director.gate == null
    }

    private fun SessionState.live(): Boolean = status == SessionStatus.PLAYING || status == SessionStatus.EPISODE_ENDED
}
